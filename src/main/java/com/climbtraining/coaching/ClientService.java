package com.climbtraining.coaching;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.goal.GoalResponses.EventResponse;
import com.climbtraining.goal.GoalResponses.GoalResponse;
import com.climbtraining.goal.GoalService;
import com.climbtraining.gym.GymResponses.MyEquipment;
import com.climbtraining.gym.GymResponses.MyGym;
import com.climbtraining.gym.MyGymService;
import com.climbtraining.injury.InjuryResponses.CoachInjuryView;
import com.climbtraining.injury.InjuryService;
import com.climbtraining.goal.TrainingEventService;
import com.climbtraining.user.UnitPreference;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The coach's read-only view of a client (SPEC §8 {@code GET /clients/{athleteId}}): profile, goals, events,
 * equipment and gyms, and the injuries the athlete shares with this coach (SPEC §4.10).
 */
@Service
public class ClientService {

	private final UserService userService;

	private final UserRepository users;

	private final PermissionService permissions;

	private final GoalService goals;

	private final TrainingEventService events;

	private final InjuryService injuries;

	private final MyGymService kit;

	public ClientService(UserService userService, UserRepository users, PermissionService permissions,
			GoalService goals, TrainingEventService events, InjuryService injuries, MyGymService kit) {
		this.userService = userService;
		this.users = users;
		this.permissions = permissions;
		this.goals = goals;
		this.events = events;
		this.injuries = injuries;
		this.kit = kit;
	}

	/** {@code timezone} is included because every date in the athlete's data is local to it (SPEC §7.1). */
	public record AthleteProfile(Long id, String displayName, String timezone, UnitPreference unitPreference,
			BigDecimal bodyWeightKg, String preferredBoulderGradeSystem, String preferredRouteGradeSystem) {

		static AthleteProfile from(User user) {
			return new AthleteProfile(user.getId(), user.getDisplayName(), user.getTimezone(),
					user.getUnitPreference(), user.getBodyWeightKg(), user.getPreferredBoulderGradeSystem(),
					user.getPreferredRouteGradeSystem());
		}

	}

	public record ClientOverview(AthleteProfile athlete, List<GoalResponse> goals, List<EventResponse> events,
			List<CoachInjuryView> injuries, List<MyEquipment> equipment, List<MyGym> gyms) {

	}

	@Transactional(readOnly = true)
	public ClientOverview overview(Long coachId, Long athleteId) {
		User coach = userService.getCurrent(coachId);
		User athlete = users.findById(athleteId)
			.filter(User::isActive)
			.filter(a -> permissions.isActiveCoachOf(coach.getId(), a.getId()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "client-not-found", "Client not found."));
		return new ClientOverview(AthleteProfile.from(athlete), goals.listAll(athlete.getId()),
				events.listAll(athlete.getId()), injuries.visibleTo(athlete.getId(), coach.getId()),
				kit.equipment(athlete.getId()), kit.gyms(athlete.getId()));
	}

}
