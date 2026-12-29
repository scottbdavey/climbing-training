package com.climbtraining.coaching;

import com.climbtraining.auth.TokenGenerator;
import com.climbtraining.coaching.CoachingResponses.InviteResponse;
import com.climbtraining.coaching.CoachingResponses.RelationshipResponse;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.mail.InviteEmailEvent;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Invites and coach–client relationships (SPEC §4.1, §8 "Coaching"). Invites and relationships the caller
 * is not party to are reported as {@code 404} so their existence isn't leaked (SPEC §6.1).
 */
@Service
public class CoachingService {

	static final Duration INVITE_TTL = Duration.ofDays(14);

	public enum InviteBox {

		INCOMING, OUTGOING;

		/** Parses the lower-case {@code ?direction=incoming|outgoing} query parameter. */
		public static InviteBox fromParam(String value) {
			for (InviteBox box : values()) {
				if (box.name().equalsIgnoreCase(value.trim())) {
					return box;
				}
			}
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid-direction",
					"direction must be 'incoming' or 'outgoing'.");
		}

	}

	private final UserService userService;

	private final UserRepository users;

	private final CoachProfileRepository profiles;

	private final CoachInviteRepository invites;

	private final CoachClientRepository relationships;

	private final TokenGenerator tokenGenerator;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	public CoachingService(UserService userService, UserRepository users, CoachProfileRepository profiles,
			CoachInviteRepository invites, CoachClientRepository relationships, TokenGenerator tokenGenerator,
			ApplicationEventPublisher events, Clock clock) {
		this.userService = userService;
		this.users = users;
		this.profiles = profiles;
		this.invites = invites;
		this.relationships = relationships;
		this.tokenGenerator = tokenGenerator;
		this.events = events;
		this.clock = clock;
	}

	/**
	 * Invites by email or, without an email, creates a shareable code. The response for an email invite is the
	 * same whether or not the address has an account; addresses without one are emailed a code instead.
	 */
	@Transactional
	public InviteResponse createInvite(Long userId, CoachingRequests.CreateInvite request) {
		User inviter = userService.getCurrent(userId);
		Instant now = clock.instant();
		if (!inviter.isEmailVerified()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "email-not-verified",
					"Verify your email address before sending invites.");
		}
		InviteDirection direction = request.direction();
		if (direction == InviteDirection.COACH_TO_CLIENT && !profiles.existsByUserId(inviter.getId())) {
			throw coachProfileRequired("Create a coach profile before inviting clients.");
		}
		Instant expiresAt = now.plus(INVITE_TTL);

		if (request.email() == null || request.email().isBlank()) {
			String code = tokenGenerator.newToken();
			CoachInvite invite = invites.save(
					new CoachInvite(inviter, direction, null, null, tokenGenerator.hash(code), expiresAt));
			return InviteResponse.from(invite, now, code);
		}

		String email = User.normalizeEmail(request.email());
		if (email.equals(inviter.getEmail())) {
			throw cannotInviteSelf();
		}
		if (invites.existsPendingTo(inviter.getId(), direction, email, now)) {
			throw new ApiException(HttpStatus.CONFLICT, "invite-pending",
					"You already have a pending invite to this email address.");
		}
		User invitee = users.findByEmail(email).filter(User::isActive).orElse(null);
		if (invitee != null && activeRelationshipExists(direction, inviter, invitee)) {
			throw relationshipExists();
		}
		String code = invitee == null ? tokenGenerator.newToken() : null;
		CoachInvite invite = invites.save(new CoachInvite(inviter, direction, email, invitee,
				code == null ? null : tokenGenerator.hash(code), expiresAt));
		events.publishEvent(new InviteEmailEvent(email, invitee == null ? null : invitee.getDisplayName(),
				inviter.getDisplayName(), direction == InviteDirection.COACH_TO_CLIENT, code));
		if (invitee != null) {
			events.publishEvent(new InviteEvent(InviteEvent.Type.RECEIVED, invite.getId(), invitee.getId(),
					inviter.getId(), direction));
		}
		return InviteResponse.from(invite, now, null);
	}

	@Transactional(readOnly = true)
	public PageResponse<InviteResponse> listInvites(Long userId, InviteBox box, Pageable pageable) {
		User user = userService.getCurrent(userId);
		Instant now = clock.instant();
		var page = switch (box) {
			case INCOMING -> invites.findIncoming(user.getId(), user.getEmail(), user.isEmailVerified(), pageable);
			case OUTGOING -> invites.findOutgoing(user.getId(), pageable);
		};
		return PageResponse.from(page, invite -> InviteResponse.from(invite, now, null));
	}

	@Transactional
	public RelationshipResponse accept(Long userId, Long inviteId) {
		User user = userService.getCurrent(userId);
		CoachInvite invite = findVisibleInvite(inviteId, user);
		if (!invite.isAddressedTo(user)) {
			throw notInvitee();
		}
		return startRelationship(invite, user);
	}

	@Transactional
	public InviteResponse decline(Long userId, Long inviteId) {
		User user = userService.getCurrent(userId);
		Instant now = clock.instant();
		CoachInvite invite = findVisibleInvite(inviteId, user);
		if (!invite.isAddressedTo(user)) {
			throw notInvitee();
		}
		requirePending(invite, now);
		invite.decline(now);
		events.publishEvent(new InviteEvent(InviteEvent.Type.DECLINED, invite.getId(), invite.getInviter().getId(),
				user.getId(), invite.getDirection()));
		return InviteResponse.from(invite, now, null);
	}

	@Transactional
	public InviteResponse revoke(Long userId, Long inviteId) {
		User user = userService.getCurrent(userId);
		Instant now = clock.instant();
		CoachInvite invite = findVisibleInvite(inviteId, user);
		if (!invite.isInviter(user)) {
			throw new ApiException(HttpStatus.FORBIDDEN, "not-inviter", "Only the sender can revoke this invite.");
		}
		requirePending(invite, now);
		invite.revoke(now);
		return InviteResponse.from(invite, now, null);
	}

	/** Accepts a code invite; whoever holds the code becomes the other party. */
	@Transactional
	public RelationshipResponse redeem(Long userId, String code) {
		User user = userService.getCurrent(userId);
		CoachInvite invite = invites.findByInviteCodeHash(tokenGenerator.hash(code.trim()))
			.filter(i -> i.getInviter().isActive())
			.orElseThrow(CoachingService::inviteNotFound);
		if (invite.isInviter(user)) {
			throw cannotInviteSelf();
		}
		return startRelationship(invite, user);
	}

	@Transactional(readOnly = true)
	public PageResponse<RelationshipResponse> listCoaches(Long userId, Pageable pageable) {
		User user = userService.getCurrent(userId);
		return PageResponse.from(relationships.findActiveCoaches(user.getId(), pageable),
				relationship -> RelationshipResponse.from(relationship, user));
	}

	@Transactional(readOnly = true)
	public PageResponse<RelationshipResponse> listClients(Long userId, Pageable pageable) {
		User user = userService.getCurrent(userId);
		return PageResponse.from(relationships.findActiveClients(user.getId(), pageable),
				relationship -> RelationshipResponse.from(relationship, user));
	}

	/**
	 * Either party can end a relationship. Listeners to {@link RelationshipEndedEvent} cancel the coach's
	 * future sessions in the same transaction (SPEC §6.3).
	 */
	@Transactional
	public RelationshipResponse end(Long userId, Long relationshipId) {
		User user = userService.getCurrent(userId);
		CoachClient relationship = relationships.findById(relationshipId)
			.filter(r -> r.involves(user))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "relationship-not-found",
					"Relationship not found."));
		if (!relationship.isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, "relationship-ended", "This relationship has already ended.");
		}
		relationship.end(user, clock.instant());
		events.publishEvent(new RelationshipEndedEvent(relationship.getId(), relationship.getCoach().getId(),
				relationship.getClient().getId(), user.getId()));
		return RelationshipResponse.from(relationship, user);
	}

	private RelationshipResponse startRelationship(CoachInvite invite, User accepter) {
		Instant now = clock.instant();
		requirePending(invite, now);
		User inviter = invite.getInviter();
		boolean inviterIsCoach = invite.getDirection() == InviteDirection.COACH_TO_CLIENT;
		User coach = inviterIsCoach ? inviter : accepter;
		User client = inviterIsCoach ? accepter : inviter;
		if (Objects.equals(coach.getId(), client.getId())) {
			throw cannotInviteSelf();
		}
		if (!profiles.existsByUserId(coach.getId())) {
			throw coachProfileRequired(inviterIsCoach ? "The inviting coach no longer has a coach profile."
					: "Create a coach profile before accepting a coaching request.");
		}
		if (relationships.existsActive(coach.getId(), client.getId())) {
			throw relationshipExists();
		}
		invite.accept(accepter, now);
		CoachClient relationship;
		try {
			relationship = relationships.saveAndFlush(new CoachClient(coach, client, now));
		}
		catch (DataIntegrityViolationException ex) {
			// Lost a race with a concurrent accept for the same pair.
			throw relationshipExists();
		}
		events.publishEvent(new InviteEvent(InviteEvent.Type.ACCEPTED, invite.getId(), inviter.getId(),
				accepter.getId(), invite.getDirection()));
		return RelationshipResponse.from(relationship, accepter);
	}

	private CoachInvite findVisibleInvite(Long inviteId, User user) {
		return invites.findById(inviteId)
			.filter(invite -> invite.getInviter().isActive())
			.filter(invite -> invite.isInviter(user) || invite.isAddressedTo(user))
			.orElseThrow(CoachingService::inviteNotFound);
	}

	private boolean activeRelationshipExists(InviteDirection direction, User inviter, User invitee) {
		return direction == InviteDirection.COACH_TO_CLIENT
				? relationships.existsActive(inviter.getId(), invitee.getId())
				: relationships.existsActive(invitee.getId(), inviter.getId());
	}

	private static void requirePending(CoachInvite invite, Instant now) {
		InviteStatus status = invite.effectiveStatus(now);
		if (status != InviteStatus.PENDING) {
			throw new ApiException(HttpStatus.CONFLICT, "invite-not-pending",
					"This invite is " + status.name().toLowerCase(Locale.ROOT) + ".");
		}
	}

	private static ApiException inviteNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "invite-not-found", "Invite not found.");
	}

	private static ApiException notInvitee() {
		return new ApiException(HttpStatus.FORBIDDEN, "not-invitee", "Only the invited user can respond to this invite.");
	}

	private static ApiException cannotInviteSelf() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "cannot-invite-self",
				"You cannot start a coaching relationship with yourself.");
	}

	private static ApiException relationshipExists() {
		return new ApiException(HttpStatus.CONFLICT, "relationship-exists",
				"An active coaching relationship already exists between you.");
	}

	private static ApiException coachProfileRequired(String detail) {
		return new ApiException(HttpStatus.CONFLICT, "coach-profile-required", detail);
	}

}
