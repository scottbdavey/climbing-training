package com.climbtraining.injury;

import com.climbtraining.coaching.PermissionService;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.injury.InjuryResponses.CoachInjuryView;
import com.climbtraining.injury.InjuryResponses.InjuryResponse;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The athlete's injuries (SPEC §4.10). Only the athlete reads and writes them here; coaches see the ones
 * shared with them through the client overview, and safety checks see all of them.
 */
@Service
public class InjuryService {

	private final UserService userService;

	private final UserRepository users;

	private final InjuryRepository injuries;

	private final PermissionService permissions;

	private final Clock clock;

	public InjuryService(UserService userService, UserRepository users, InjuryRepository injuries,
			PermissionService permissions, Clock clock) {
		this.userService = userService;
		this.users = users;
		this.injuries = injuries;
		this.permissions = permissions;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<InjuryResponse> list(Long userId) {
		return injuries.findForUser(userId).stream().map(InjuryResponse::from).toList();
	}

	@Transactional
	public InjuryResponse create(Long userId, InjuryRequests.CreateInjury request) {
		User user = userService.getCurrent(userId);
		if (user.getHealthDataConsentAt() == null) {
			if (!Boolean.TRUE.equals(request.healthDataConsent())) {
				throw unprocessable("health-data-consent-required",
						"Injuries are health data. Confirm healthDataConsent to store them.");
			}
			user.recordHealthDataConsent(clock.instant());
		}
		Injury injury = new Injury(user, request.bodyArea(), request.side(), request.severity(), request.onsetDate());
		injury.setNotes(blankToNull(request.notes()));
		applyStatus(injury, request.status() == null ? InjuryStatus.ACTIVE : request.status(), request.resolvedDate(),
				user);
		InjuryVisibility visibility = request.visibility() == null ? InjuryVisibility.ALL_COACHES
				: request.visibility();
		injury.restrictTo(visibility, coaches(user, visibility, request.coachIds()));
		injuries.saveAndFlush(injury);
		return InjuryResponse.from(injury);
	}

	@Transactional(readOnly = true)
	public InjuryResponse get(Long userId, Long injuryId) {
		return InjuryResponse.from(findOwn(userId, injuryId));
	}

	@Transactional
	public InjuryResponse update(Long userId, Long injuryId, InjuryRequests.UpdateInjury request) {
		Injury injury = findOwn(userId, injuryId);
		if (request.bodyArea() != null) {
			injury.setBodyArea(request.bodyArea());
		}
		if (request.side() != null) {
			injury.setSide(request.side());
		}
		if (request.severity() != null) {
			injury.setSeverity(request.severity());
		}
		if (request.onsetDate() != null) {
			injury.setOnsetDate(request.onsetDate());
		}
		if (request.notes() != null) {
			injury.setNotes(blankToNull(request.notes().orElse(null)));
		}
		LocalDate resolved = request.resolvedDate() != null ? request.resolvedDate().orElse(null)
				: injury.getResolvedDate();
		applyStatus(injury, request.status() != null ? request.status() : injury.getStatus(), resolved,
				injury.getUser());
		injuries.flush();
		return InjuryResponse.from(injury);
	}

	@Transactional
	public void delete(Long userId, Long injuryId) {
		injuries.delete(findOwn(userId, injuryId));
	}

	/** Takes effect at once: coaches no longer on the list stop seeing the injury immediately (SPEC §9). */
	@Transactional
	public InjuryResponse setVisibility(Long userId, Long injuryId, InjuryRequests.Visibility request) {
		Injury injury = findOwn(userId, injuryId);
		injury.restrictTo(request.visibility(), coaches(injury.getUser(), request.visibility(), request.coachIds()));
		injuries.flush();
		return InjuryResponse.from(injury);
	}

	/** For the coach's client overview; the caller has already checked the coaching relationship. */
	@Transactional(readOnly = true)
	public List<CoachInjuryView> visibleTo(Long athleteId, Long coachId) {
		return injuries.findVisibleTo(athleteId, coachId).stream().map(CoachInjuryView::from).toList();
	}

	/** A resolved injury needs a resolved date: today in the athlete's zone unless given. */
	private void applyStatus(Injury injury, InjuryStatus status, LocalDate resolvedDate, User athlete) {
		injury.setStatus(status);
		if (status == InjuryStatus.RESOLVED && resolvedDate == null) {
			resolvedDate = LocalDate.now(clock.withZone(ZoneId.of(athlete.getTimezone())));
		}
		if (resolvedDate != null && resolvedDate.isBefore(injury.getOnsetDate())) {
			throw unprocessable("invalid-dates", "resolvedDate can't be before onsetDate.");
		}
		injury.setResolvedDate(resolvedDate);
	}

	/** Chosen coaches must be the athlete's active coaches. */
	private List<User> coaches(User athlete, InjuryVisibility visibility, List<Long> coachIds) {
		if (visibility != InjuryVisibility.SELECTED_COACHES || coachIds == null) {
			return List.of();
		}
		List<User> chosen = new ArrayList<>();
		for (Long coachId : new LinkedHashSet<>(coachIds)) {
			if (!permissions.isActiveCoachOf(coachId, athlete.getId())) {
				throw unprocessable("not-your-coach", "User " + coachId + " is not one of your active coaches.");
			}
			chosen.add(users.getReferenceById(coachId));
		}
		return chosen;
	}

	private Injury findOwn(Long userId, Long injuryId) {
		return injuries.findByIdAndUserId(injuryId, userId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "injury-not-found", "Injury not found."));
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
