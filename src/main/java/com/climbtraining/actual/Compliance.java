package com.climbtraining.actual;

import com.climbtraining.plan.ExercisePrescription;
import com.climbtraining.plan.PlannedSession;
import com.climbtraining.plan.PrescriptionSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Matching logged sets to prescribed ones (SPEC §4.5). Derived on demand, never stored. */
final class Compliance {

	private Compliance() {
	}

	/** The actual exercises fulfilling one of {@code session}'s prescriptions. */
	static List<ActualExercise> exercisesFor(PlannedSession session, ActualSession actual) {
		return actual.getExercises()
			.stream()
			.filter(e -> e.getPrescription() != null
					&& Objects.equals(e.getPrescription().getSession().getId(), session.getId()))
			.toList();
	}

	static Set<Long> loggedSetIds(PlannedSession session, ActualSession actual) {
		Set<Long> logged = new HashSet<>();
		for (ActualExercise exercise : exercisesFor(session, actual)) {
			for (ActualSet set : exercise.getSets()) {
				if (set.getPrescriptionSet() != null) {
					logged.add(set.getPrescriptionSet().getId());
				}
			}
		}
		return logged;
	}

	static List<PrescriptionSet> prescribedSets(PlannedSession session) {
		return session.getPrescriptions().stream().map(ExercisePrescription::getSets).flatMap(List::stream).toList();
	}

	/** A session with nothing prescribed counts as complete once linked. */
	static boolean allSetsLogged(PlannedSession session, ActualSession actual) {
		Set<Long> logged = loggedSetIds(session, actual);
		return prescribedSets(session).stream().allMatch(set -> logged.contains(set.getId()));
	}

	/** Re-derives COMPLETED/PARTIAL for every session {@code actual} is linked to. */
	static void refresh(ActualSession actual) {
		for (ActualSessionLink link : actual.getLinks()) {
			link.getScheduledSession()
				.markLinked(allSetsLogged(link.getScheduledSession().getPlannedSession(), actual));
		}
	}

}
