package com.climbtraining.coaching;

import com.climbtraining.user.User;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Response bodies for the coaching endpoints. */
public final class CoachingResponses {

	private CoachingResponses() {
	}

	public record UserSummary(Long id, String displayName) {

		static UserSummary from(User user) {
			return new UserSummary(user.getId(), user.getDisplayName());
		}

	}

	public record Speciality(String code, String name) {

		static Speciality from(CoachSpeciality speciality) {
			return new Speciality(speciality.getCode(), speciality.getName());
		}

	}

	public record CoachProfileResponse(Long userId, String bio, boolean acceptingClients,
			List<Speciality> specialities) {

		static CoachProfileResponse from(CoachProfile profile) {
			List<Speciality> specialities = profile.getSpecialities()
				.stream()
				.sorted(Comparator.comparing(CoachSpeciality::getName))
				.map(Speciality::from)
				.toList();
			return new CoachProfileResponse(profile.getUser().getId(), profile.getBio(), profile.isAcceptingClients(),
					specialities);
		}

	}

	/**
	 * {@code code} is only present in the response that creates a code-only invite; it is never stored or
	 * returned again. Outgoing email invites show the address but not whether it belongs to an account.
	 */
	public record InviteResponse(Long id, InviteDirection direction, InviteStatus status, UserSummary inviter,
			String inviteeEmail, String code, Instant expiresAt, Instant respondedAt, Instant createdAt) {

		static InviteResponse from(CoachInvite invite, Instant now, String code) {
			return new InviteResponse(invite.getId(), invite.getDirection(), invite.effectiveStatus(now),
					UserSummary.from(invite.getInviter()), invite.getInviteeEmail(), code, invite.getExpiresAt(),
					invite.getRespondedAt(), invite.getCreatedAt());
		}

	}

	public enum Role {

		COACH, CLIENT

	}

	/** A relationship from the viewer's side: {@code user} is the other party and {@code role} is theirs. */
	public record RelationshipResponse(Long id, UserSummary user, Role role, RelationshipStatus status,
			Instant startedAt, Instant endedAt) {

		static RelationshipResponse from(CoachClient relationship, User viewer) {
			boolean viewerIsCoach = Objects.equals(relationship.getCoach().getId(), viewer.getId());
			User other = viewerIsCoach ? relationship.getClient() : relationship.getCoach();
			return new RelationshipResponse(relationship.getId(), UserSummary.from(other),
					viewerIsCoach ? Role.CLIENT : Role.COACH, relationship.getStatus(), relationship.getStartedAt(),
					relationship.getEndedAt());
		}

	}

}
