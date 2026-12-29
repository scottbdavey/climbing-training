package com.climbtraining.injury;

import com.climbtraining.reference.BodyArea;
import com.climbtraining.user.User;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class InjuryResponses {

	private InjuryResponses() {
	}

	public record CoachRef(Long id, String displayName) {

		static CoachRef from(User user) {
			return new CoachRef(user.getId(), user.getDisplayName());
		}

	}

	/** The athlete's own view, including who a restricted injury is shared with. */
	public record InjuryResponse(Long id, BodyArea bodyArea, InjurySide side, int severity, InjuryStatus status,
			LocalDate onsetDate, LocalDate resolvedDate, String notes, InjuryVisibility visibility,
			List<CoachRef> sharedWith) {

		public static InjuryResponse from(Injury injury) {
			return new InjuryResponse(injury.getId(), injury.getBodyArea(), injury.getSide(), injury.getSeverity(),
					injury.getStatus(), injury.getOnsetDate(), injury.getResolvedDate(), injury.getNotes(),
					injury.getVisibility(),
					injury.getCoaches()
						.stream()
						.map(CoachRef::from)
						.sorted(Comparator.comparing(CoachRef::displayName))
						.toList());
		}

	}

	/** A coach's view: no visibility settings, so they can't tell what else is hidden from them. */
	public record CoachInjuryView(Long id, BodyArea bodyArea, InjurySide side, int severity, InjuryStatus status,
			LocalDate onsetDate, LocalDate resolvedDate, String notes) {

		public static CoachInjuryView from(Injury injury) {
			return new CoachInjuryView(injury.getId(), injury.getBodyArea(), injury.getSide(), injury.getSeverity(),
					injury.getStatus(), injury.getOnsetDate(), injury.getResolvedDate(), injury.getNotes());
		}

	}

}
