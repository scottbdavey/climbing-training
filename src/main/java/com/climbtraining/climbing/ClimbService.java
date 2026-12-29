package com.climbtraining.climbing;

import com.climbtraining.climbing.ClimbResponses.ClimbResponse;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.gym.GymService;
import com.climbtraining.reference.Grade;
import com.climbtraining.reference.GradeConverter;
import com.climbtraining.reference.GradeRepository;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.util.Locale;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The signed-in user's own climbs (SPEC §4.6). Coaches see climbs only through linked actual sessions. */
@Service
public class ClimbService {

	private final UserService userService;

	private final ClimbRepository climbs;

	private final GradeRepository grades;

	private final GradeConverter converter;

	private final GymService gyms;

	public ClimbService(UserService userService, ClimbRepository climbs, GradeRepository grades,
			GradeConverter converter, GymService gyms) {
		this.userService = userService;
		this.climbs = climbs;
		this.grades = grades;
		this.converter = converter;
		this.gyms = gyms;
	}

	@Transactional(readOnly = true)
	public PageResponse<ClimbResponse> list(Long userId, Boolean project, ClimbDiscipline discipline, String q,
			Pageable pageable) {
		User user = userService.getCurrent(userId);
		String pattern = q == null || q.isBlank() ? "%" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
		GradeConverter.ForViewer display = converter.forViewer(user);
		return PageResponse.from(climbs.search(user.getId(), project, discipline, pattern, pageable),
				climb -> ClimbResponse.from(climb, display));
	}

	@Transactional(readOnly = true)
	public ClimbResponse get(Long userId, Long climbId) {
		User user = userService.getCurrent(userId);
		return ClimbResponse.from(findOwned(user, climbId), converter.forViewer(user));
	}

	@Transactional
	public ClimbResponse create(Long userId, ClimbRequests.CreateClimb request) {
		User user = userService.getCurrent(userId);
		Climb climb = createFor(user, request);
		return ClimbResponse.from(climb, converter.forViewer(user));
	}

	/** Also used when an attempt names a new climb inline. */
	@Transactional
	public Climb createFor(User owner, ClimbRequests.CreateClimb request) {
		Climb climb = new Climb(owner, request.discipline(), findGrade(request.gradeId()));
		climb.setName(blankToNull(request.name()));
		climb.setCragText(blankToNull(request.cragText()));
		climb.setGym(request.gymId() == null ? null : gyms.findCurrent(request.gymId()));
		climb.setBoardType(request.boardType());
		climb.setBoardAngleDeg(request.boardAngleDeg());
		climb.setProject(Boolean.TRUE.equals(request.project()));
		validate(climb);
		return climbs.saveAndFlush(climb);
	}

	@Transactional
	public ClimbResponse update(Long userId, Long climbId, ClimbRequests.UpdateClimb request) {
		User user = userService.getCurrent(userId);
		Climb climb = findOwned(user, climbId);
		if (request.name() != null) {
			climb.setName(blankToNull(request.name().orElse(null)));
		}
		if (request.discipline() != null) {
			climb.setDiscipline(request.discipline());
		}
		if (request.gradeId() != null) {
			climb.setGrade(findGrade(request.gradeId()));
		}
		if (request.cragText() != null) {
			climb.setCragText(blankToNull(request.cragText().orElse(null)));
		}
		if (request.gymId() != null) {
			climb.setGym(request.gymId().map(gyms::findCurrent).orElse(null));
		}
		if (request.boardType() != null) {
			climb.setBoardType(request.boardType().orElse(null));
		}
		if (request.boardAngleDeg() != null) {
			climb.setBoardAngleDeg(request.boardAngleDeg().orElse(null));
		}
		if (request.project() != null) {
			climb.setProject(request.project());
		}
		if (request.sentAt() != null) {
			climb.setSentAt(request.sentAt().orElse(null));
		}
		validate(climb);
		climbs.flush();
		return ClimbResponse.from(climb, converter.forViewer(user));
	}

	/** Other users' climbs don't exist as far as the caller can tell. */
	public Climb findOwned(User user, Long climbId) {
		return climbs.findByIdAndOwnerId(climbId, user.getId())
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "climb-not-found", "Climb not found."));
	}

	private static void validate(Climb climb) {
		if (climb.getGrade().getSystem().getScale() != climb.getDiscipline().gradeScale()) {
			throw unprocessable("grade-discipline-mismatch", "A " + climb.getDiscipline().name().toLowerCase(Locale.ROOT)
					+ " climb needs a grade on the " + climb.getDiscipline().gradeScale().name().toLowerCase(Locale.ROOT)
					+ " scale.");
		}
		if (climb.getDiscipline() != ClimbDiscipline.BOARD
				&& (climb.getBoardType() != null || climb.getBoardAngleDeg() != null)) {
			throw unprocessable("board-fields-not-allowed", "Board type and angle are only for board climbs.");
		}
	}

	private Grade findGrade(Long gradeId) {
		return grades.findWithSystemById(gradeId)
			.orElseThrow(() -> unprocessable("unknown-grade", "Grade " + gradeId + " does not exist."));
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
