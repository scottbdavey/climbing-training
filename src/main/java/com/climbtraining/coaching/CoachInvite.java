package com.climbtraining.coaching;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;

/**
 * An invitation to start a coaching relationship (SPEC §4.1). It targets an existing user, an email
 * address with no account yet (plus a code sent to that address), or no one (a shareable code only).
 */
@Entity
@Table(name = "coach_invite")
public class CoachInvite extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "inviter_user_id", nullable = false, updatable = false)
	private User inviter;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24, updatable = false)
	private InviteDirection direction;

	@Column(name = "invitee_email", length = 320, updatable = false)
	private String inviteeEmail;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "invitee_user_id")
	private User inviteeUser;

	@Column(name = "invite_code_hash", length = 64, updatable = false)
	private String inviteCodeHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private InviteStatus status = InviteStatus.PENDING;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "responded_at")
	private Instant respondedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "accepted_by_user_id")
	private User acceptedBy;

	@Version
	@Column(nullable = false)
	private int version;

	protected CoachInvite() {
	}

	public CoachInvite(User inviter, InviteDirection direction, String inviteeEmail, User inviteeUser,
			String inviteCodeHash, Instant expiresAt) {
		this.inviter = inviter;
		this.direction = direction;
		this.inviteeEmail = inviteeEmail;
		this.inviteeUser = inviteeUser;
		this.inviteCodeHash = inviteCodeHash;
		this.expiresAt = expiresAt;
	}

	/** Pending invites past their expiry read as {@code EXPIRED} without needing a sweeper job. */
	public InviteStatus effectiveStatus(Instant now) {
		return status == InviteStatus.PENDING && !expiresAt.isAfter(now) ? InviteStatus.EXPIRED : status;
	}

	public boolean isPending(Instant now) {
		return effectiveStatus(now) == InviteStatus.PENDING;
	}

	public boolean isInviter(User user) {
		return Objects.equals(inviter.getId(), user.getId());
	}

	/**
	 * Whether {@code user} is the named invitee. Invites sent to an address before it had an account match
	 * by email, but only once that email is verified so registering someone else's address reveals nothing.
	 */
	public boolean isAddressedTo(User user) {
		if (inviteeUser != null) {
			return Objects.equals(inviteeUser.getId(), user.getId());
		}
		return inviteeEmail != null && user.isEmailVerified() && inviteeEmail.equals(user.getEmail());
	}

	public void accept(User acceptedBy, Instant now) {
		this.status = InviteStatus.ACCEPTED;
		this.acceptedBy = acceptedBy;
		this.respondedAt = now;
	}

	public void decline(Instant now) {
		this.status = InviteStatus.DECLINED;
		this.respondedAt = now;
	}

	public void revoke(Instant now) {
		this.status = InviteStatus.REVOKED;
		this.respondedAt = now;
	}

	public User getInviter() {
		return inviter;
	}

	public InviteDirection getDirection() {
		return direction;
	}

	public String getInviteeEmail() {
		return inviteeEmail;
	}

	public User getInviteeUser() {
		return inviteeUser;
	}

	public boolean hasCode() {
		return inviteCodeHash != null;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getRespondedAt() {
		return respondedAt;
	}

	public User getAcceptedBy() {
		return acceptedBy;
	}

}
