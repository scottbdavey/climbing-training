package com.climbtraining.auth;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.mail.AuthEmailEvent;
import com.climbtraining.user.Timezones;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration, login, refresh-token rotation, email verification and password reset (SPEC §7.4, §7.5).
 * Methods that record security state before failing use {@code noRollbackFor} so that state persists.
 */
@Service
public class AuthService {

	private final UserRepository users;

	private final RefreshTokenRepository refreshTokens;

	private final OneTimeTokenRepository oneTimeTokens;

	private final PasswordEncoder passwordEncoder;

	private final AccessTokenService accessTokens;

	private final TokenGenerator tokenGenerator;

	private final ApplicationEventPublisher events;

	private final AuthProperties properties;

	private final Clock clock;

	/** Hash compared against when the email is unknown, so response timing doesn't reveal registered emails. */
	private final String dummyPasswordHash;

	public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
			OneTimeTokenRepository oneTimeTokens, PasswordEncoder passwordEncoder, AccessTokenService accessTokens,
			TokenGenerator tokenGenerator, ApplicationEventPublisher events, AuthProperties properties, Clock clock) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.oneTimeTokens = oneTimeTokens;
		this.passwordEncoder = passwordEncoder;
		this.accessTokens = accessTokens;
		this.tokenGenerator = tokenGenerator;
		this.events = events;
		this.properties = properties;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
	}

	@Transactional
	public AuthResponse register(AuthRequests.Register request) {
		String email = User.normalizeEmail(request.email());
		String timezone = Timezones.requireValid(request.timezone());
		if (users.existsByEmail(email)) {
			throw emailTaken();
		}
		User user;
		try {
			user = users.saveAndFlush(new User(email, passwordEncoder.encode(request.password()),
					request.displayName().trim(), timezone));
		}
		catch (DataIntegrityViolationException ex) {
			throw emailTaken();
		}
		issueOneTimeToken(user, OneTimeTokenPurpose.EMAIL_VERIFICATION);
		return issueTokens(user, UUID.randomUUID());
	}

	@Transactional(noRollbackFor = ApiException.class)
	public AuthResponse login(AuthRequests.Login request) {
		Instant now = clock.instant();
		User user = users.findByEmail(User.normalizeEmail(request.email())).filter(User::isActive).orElse(null);
		if (user == null) {
			passwordEncoder.matches(request.password(), dummyPasswordHash);
			throw invalidCredentials();
		}
		// Locked accounts get the same response as a wrong password, so lockout doesn't confirm the email exists.
		if (user.isLocked(now)) {
			throw invalidCredentials();
		}
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			user.recordFailedLogin(now, properties.maxFailedLogins(), properties.lockDuration());
			throw invalidCredentials();
		}
		user.recordSuccessfulLogin();
		return issueTokens(user, UUID.randomUUID());
	}

	@Transactional(noRollbackFor = ApiException.class)
	public AuthResponse refresh(String rawRefreshToken) {
		Instant now = clock.instant();
		RefreshToken current = refreshTokens.findForUpdateByTokenHash(tokenGenerator.hash(rawRefreshToken))
			.orElseThrow(AuthService::invalidRefreshToken);
		if (current.isRevoked()) {
			// A rotated token was presented again: assume it was stolen and end every session in the family.
			refreshTokens.revokeFamily(current.getFamilyId(), now);
			throw invalidRefreshToken();
		}
		if (current.isExpired(now) || !current.getUser().isActive()) {
			throw invalidRefreshToken();
		}
		IssuedRefreshToken next = createRefreshToken(current.getUser(), current.getFamilyId());
		current.rotateTo(next.entity(), now);
		return toResponse(current.getUser(), next);
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		refreshTokens.findByTokenHash(tokenGenerator.hash(rawRefreshToken))
			.ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
	}

	@Transactional
	public void verifyEmail(String rawToken) {
		OneTimeToken token = consumeOneTimeToken(rawToken, OneTimeTokenPurpose.EMAIL_VERIFICATION);
		token.getUser().markEmailVerified(clock.instant());
	}

	@Transactional
	public void resendVerification(Long userId) {
		User user = users.findById(userId)
			.filter(User::isActive)
			.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "invalid-token",
					"The access token no longer refers to an active user."));
		if (user.isEmailVerified()) {
			throw new ApiException(HttpStatus.CONFLICT, "email-already-verified", "Email is already verified.");
		}
		issueOneTimeToken(user, OneTimeTokenPurpose.EMAIL_VERIFICATION);
	}

	/** Always succeeds from the caller's point of view so it can't be used to discover registered emails. */
	@Transactional
	public void requestPasswordReset(String email) {
		users.findByEmail(User.normalizeEmail(email))
			.filter(User::isActive)
			.ifPresent(user -> issueOneTimeToken(user, OneTimeTokenPurpose.PASSWORD_RESET));
	}

	@Transactional
	public void confirmPasswordReset(String rawToken, String newPassword) {
		Instant now = clock.instant();
		OneTimeToken token = consumeOneTimeToken(rawToken, OneTimeTokenPurpose.PASSWORD_RESET);
		User user = token.getUser();
		user.changePassword(passwordEncoder.encode(newPassword));
		// Receiving the reset email proves ownership of the address.
		user.markEmailVerified(now);
		refreshTokens.revokeAllForUser(user.getId(), now);
		oneTimeTokens.invalidateOutstanding(user.getId(), OneTimeTokenPurpose.PASSWORD_RESET, now);
	}

	private OneTimeToken consumeOneTimeToken(String rawToken, OneTimeTokenPurpose purpose) {
		Instant now = clock.instant();
		OneTimeToken token = oneTimeTokens.findByTokenHashAndPurpose(tokenGenerator.hash(rawToken), purpose)
			.filter(t -> t.isUsable(now) && t.getUser().isActive())
			.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "invalid-token",
					"The link is invalid or has expired."));
		token.markUsed(now);
		return token;
	}

	private void issueOneTimeToken(User user, OneTimeTokenPurpose purpose) {
		Instant now = clock.instant();
		Duration ttl = purpose == OneTimeTokenPurpose.EMAIL_VERIFICATION ? properties.emailVerificationTtl()
				: properties.passwordResetTtl();
		oneTimeTokens.invalidateOutstanding(user.getId(), purpose, now);
		String raw = tokenGenerator.newToken();
		oneTimeTokens.save(new OneTimeToken(user, purpose, tokenGenerator.hash(raw), now.plus(ttl)));
		AuthEmailEvent.Kind kind = purpose == OneTimeTokenPurpose.EMAIL_VERIFICATION
				? AuthEmailEvent.Kind.EMAIL_VERIFICATION : AuthEmailEvent.Kind.PASSWORD_RESET;
		events.publishEvent(new AuthEmailEvent(kind, user.getEmail(), user.getDisplayName(), raw));
	}

	private AuthResponse issueTokens(User user, UUID familyId) {
		return toResponse(user, createRefreshToken(user, familyId));
	}

	private IssuedRefreshToken createRefreshToken(User user, UUID familyId) {
		String raw = tokenGenerator.newToken();
		RefreshToken entity = refreshTokens.save(new RefreshToken(user, tokenGenerator.hash(raw), familyId,
				clock.instant().plus(properties.refreshTokenTtl())));
		return new IssuedRefreshToken(raw, entity);
	}

	private AuthResponse toResponse(User user, IssuedRefreshToken refreshToken) {
		return new AuthResponse(accessTokens.issue(user), "Bearer", properties.accessTokenTtl().toSeconds(),
				refreshToken.raw(), refreshToken.entity().getExpiresAt(), UserResponse.from(user));
	}

	private static ApiException invalidCredentials() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Email or password is incorrect.");
	}

	private static ApiException invalidRefreshToken() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "invalid-refresh-token",
				"The refresh token is invalid, expired or revoked.");
	}

	private static ApiException emailTaken() {
		return new ApiException(HttpStatus.CONFLICT, "email-already-registered",
				"An account with this email already exists.");
	}

	private record IssuedRefreshToken(String raw, RefreshToken entity) {

	}

}
