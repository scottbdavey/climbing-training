package com.climbtraining.user;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "app_user")
public class User extends BaseEntity {

	@Column(nullable = false, length = 320)
	private String email;

	@Column(name = "password_hash")
	private String passwordHash;

	@Column(name = "display_name", nullable = false, length = 100)
	private String displayName;

	@Column(nullable = false, length = 64)
	private String timezone;

	@Enumerated(EnumType.STRING)
	@Column(name = "unit_preference", nullable = false, length = 16)
	private UnitPreference unitPreference = UnitPreference.METRIC;

	@Column(name = "body_weight_kg", precision = 5, scale = 2)
	private BigDecimal bodyWeightKg;

	@Column(name = "health_data_consent_at")
	private Instant healthDataConsentAt;

	@Column(name = "preferred_boulder_grade_system", length = 24)
	private String preferredBoulderGradeSystem;

	@Column(name = "preferred_route_grade_system", length = 24)
	private String preferredRouteGradeSystem;

	@Enumerated(EnumType.STRING)
	@Column(name = "system_role", nullable = false, length = 16)
	private SystemRole systemRole = SystemRole.USER;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private UserStatus status = UserStatus.ACTIVE;

	@Column(name = "email_verified_at")
	private Instant emailVerifiedAt;

	@Column(name = "failed_login_count", nullable = false)
	private int failedLoginCount;

	@Column(name = "locked_until")
	private Instant lockedUntil;

	@Version
	@Column(nullable = false)
	private int version;

	protected User() {
	}

	public User(String email, String passwordHash, String displayName, String timezone) {
		this.email = normalizeEmail(email);
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.timezone = timezone;
	}

	public static String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	public boolean isActive() {
		return status == UserStatus.ACTIVE;
	}

	public boolean isEmailVerified() {
		return emailVerifiedAt != null;
	}

	public boolean isLocked(Instant now) {
		return lockedUntil != null && lockedUntil.isAfter(now);
	}

	public void markEmailVerified(Instant now) {
		if (emailVerifiedAt == null) {
			emailVerifiedAt = now;
		}
	}

	/** Records a failed login and locks the account once {@code maxAttempts} is reached. */
	public void recordFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
		failedLoginCount++;
		if (failedLoginCount >= maxAttempts) {
			lockedUntil = now.plus(lockDuration);
			failedLoginCount = 0;
		}
	}

	public void recordSuccessfulLogin() {
		failedLoginCount = 0;
		lockedUntil = null;
	}

	public void changePassword(String newPasswordHash) {
		this.passwordHash = newPasswordHash;
		recordSuccessfulLogin();
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getTimezone() {
		return timezone;
	}

	public void setTimezone(String timezone) {
		this.timezone = timezone;
	}

	public UnitPreference getUnitPreference() {
		return unitPreference;
	}

	public void setUnitPreference(UnitPreference unitPreference) {
		this.unitPreference = unitPreference;
	}

	public BigDecimal getBodyWeightKg() {
		return bodyWeightKg;
	}

	public void setBodyWeightKg(BigDecimal bodyWeightKg) {
		this.bodyWeightKg = bodyWeightKg;
	}

	/** When the user agreed to store health data (injuries), or null if they haven't (SPEC §7.3). */
	public Instant getHealthDataConsentAt() {
		return healthDataConsentAt;
	}

	public void recordHealthDataConsent(Instant at) {
		if (healthDataConsentAt == null) {
			healthDataConsentAt = at;
		}
	}

	public String getPreferredBoulderGradeSystem() {
		return preferredBoulderGradeSystem;
	}

	public void setPreferredBoulderGradeSystem(String preferredBoulderGradeSystem) {
		this.preferredBoulderGradeSystem = preferredBoulderGradeSystem;
	}

	public String getPreferredRouteGradeSystem() {
		return preferredRouteGradeSystem;
	}

	public void setPreferredRouteGradeSystem(String preferredRouteGradeSystem) {
		this.preferredRouteGradeSystem = preferredRouteGradeSystem;
	}

	public SystemRole getSystemRole() {
		return systemRole;
	}

	public UserStatus getStatus() {
		return status;
	}

	public Instant getEmailVerifiedAt() {
		return emailVerifiedAt;
	}

	public int getFailedLoginCount() {
		return failedLoginCount;
	}

	public Instant getLockedUntil() {
		return lockedUntil;
	}

}
