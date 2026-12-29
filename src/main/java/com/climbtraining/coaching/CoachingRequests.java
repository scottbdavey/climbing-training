package com.climbtraining.coaching;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Request bodies for the coaching endpoints. */
public final class CoachingRequests {

	private CoachingRequests() {
	}

	/** {@code acceptingClients} defaults to true when omitted. */
	public record UpsertCoachProfile(@Size(max = 2000) String bio, Boolean acceptingClients,
			@NotNull @Size(max = 20) Set<@NotBlank String> specialities) {

	}

	/** Without {@code email} the invite is a shareable single-use code. */
	public record CreateInvite(@NotNull InviteDirection direction, @Email @Size(max = 320) String email) {

	}

	public record RedeemInvite(@NotBlank String code) {

	}

}
