package com.climbtraining.coaching;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Central access checks (SPEC §6.1). Callers translate a failed check into {@code 404} so the existence of
 * other users' data isn't leaked.
 */
@Service
public class PermissionService {

	private final CoachClientRepository relationships;

	public PermissionService(CoachClientRepository relationships) {
		this.relationships = relationships;
	}

	@Transactional(readOnly = true)
	public boolean isActiveCoachOf(Long coachId, Long athleteId) {
		return relationships.existsActive(coachId, athleteId);
	}

	@Transactional(readOnly = true)
	public List<Long> activeCoachIds(Long athleteId) {
		return relationships.findActiveCoachIds(athleteId);
	}

}
