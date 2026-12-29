package com.climbtraining.coaching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.climbtraining.user.User;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CoachingEntityTests {

	private static final Instant NOW = Instant.parse("2026-04-01T10:00:00Z");

	private final User coach = user(1L, "alex@example.com");

	private final User athlete = user(2L, "sam@example.com");

	@Test
	void pendingInviteReadsAsExpiredOnceExpiryPasses() {
		CoachInvite invite = new CoachInvite(coach, InviteDirection.COACH_TO_CLIENT, null, null, "hash",
				NOW.plusSeconds(60));
		assertThat(invite.effectiveStatus(NOW)).isEqualTo(InviteStatus.PENDING);
		assertThat(invite.effectiveStatus(NOW.plusSeconds(60))).isEqualTo(InviteStatus.EXPIRED);

		invite.decline(NOW);
		assertThat(invite.effectiveStatus(NOW.plusSeconds(120))).isEqualTo(InviteStatus.DECLINED);
	}

	@Test
	void inviteToExistingUserMatchesByUserOnly() {
		CoachInvite invite = new CoachInvite(coach, InviteDirection.COACH_TO_CLIENT, athlete.getEmail(), athlete,
				null, NOW.plusSeconds(60));
		assertThat(invite.isAddressedTo(athlete)).isTrue();
		assertThat(invite.isAddressedTo(coach)).isFalse();
		assertThat(invite.isInviter(coach)).isTrue();
	}

	@Test
	void inviteToEmailMatchesOnlyAVerifiedOwnerOfThatEmail() {
		CoachInvite invite = new CoachInvite(coach, InviteDirection.COACH_TO_CLIENT, "new@example.com", null, "hash",
				NOW.plusSeconds(60));
		User registered = user(3L, "new@example.com");
		assertThat(invite.isAddressedTo(registered)).isFalse();

		registered.markEmailVerified(NOW);
		assertThat(invite.isAddressedTo(registered)).isTrue();
		assertThat(invite.isAddressedTo(athlete)).isFalse();
	}

	@Test
	void relationshipCannotBeWithSelfAndEndingRecordsWhoAndWhen() {
		assertThatIllegalArgumentException().isThrownBy(() -> new CoachClient(coach, coach, NOW));

		CoachClient relationship = new CoachClient(coach, athlete, NOW);
		assertThat(relationship.isActive()).isTrue();
		assertThat(relationship.involves(athlete)).isTrue();
		assertThat(relationship.involves(user(9L, "x@example.com"))).isFalse();

		relationship.end(athlete, NOW.plusSeconds(5));
		assertThat(relationship.getStatus()).isEqualTo(RelationshipStatus.ENDED);
		assertThat(relationship.getEndedAt()).isEqualTo(NOW.plusSeconds(5));
	}

	private static User user(Long id, String email) {
		User user = new User(email, "hash", "Name", "Europe/London");
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

}
