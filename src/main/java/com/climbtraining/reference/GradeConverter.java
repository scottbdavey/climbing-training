package com.climbtraining.reference;

import com.climbtraining.user.User;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Shows a grade in the viewer's preferred system for its scale (SPEC §4.7, §9): the grade in that system
 * with the closest normalized difficulty, ties going to the lower grade. Grades are always stored as
 * entered; this is display only.
 */
@Component
public class GradeConverter {

	private final GradeRepository grades;

	private final GradeSystemRepository systems;

	public GradeConverter(GradeRepository grades, GradeSystemRepository systems) {
		this.grades = grades;
		this.systems = systems;
	}

	/** A converter for one viewer, caching each target system's grades for the duration of a response. */
	public ForViewer forViewer(User viewer) {
		return new ForViewer(viewer);
	}

	public final class ForViewer {

		private final User viewer;

		private final Map<String, List<Grade>> bySystem = new HashMap<>();

		private ForViewer(User viewer) {
			this.viewer = viewer;
		}

		/** The equivalent grade, or empty when it's already in the preferred system or there is no preference. */
		public Optional<Grade> display(Grade grade) {
			String code = grade.getSystem().getScale() == GradeScale.BOULDER ? viewer.getPreferredBoulderGradeSystem()
					: viewer.getPreferredRouteGradeSystem();
			if (code == null || code.equals(grade.getSystem().getCode())) {
				return Optional.empty();
			}
			List<Grade> options = bySystem.computeIfAbsent(code, this::gradesIn);
			Grade best = null;
			BigDecimal bestGap = null;
			for (Grade option : options) {
				BigDecimal gap = option.getNormalizedDifficulty().subtract(grade.getNormalizedDifficulty()).abs();
				boolean closer = bestGap == null || gap.compareTo(bestGap) < 0;
				boolean tieButLower = bestGap != null && gap.compareTo(bestGap) == 0
						&& option.getNormalizedDifficulty().compareTo(best.getNormalizedDifficulty()) < 0;
				if (closer || tieButLower) {
					best = option;
					bestGap = gap;
				}
			}
			return Optional.ofNullable(best);
		}

		/** Only systems on the same scale are candidates; a mismatched preference yields no options. */
		private List<Grade> gradesIn(String code) {
			return systems.findByCode(code).map(system -> grades.findBySystemIdOrderBySortOrderAsc(system.getId()))
				.orElse(List.of());
		}

	}

}
