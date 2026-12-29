package com.climbtraining.goal;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.goal.GoalResponses.EventResponse;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The athlete's own training events (SPEC §4.2). Events of other users are reported as {@code 404}. */
@Service
public class TrainingEventService {

	private final UserService userService;

	private final TrainingEventRepository events;

	public TrainingEventService(UserService userService, TrainingEventRepository events) {
		this.userService = userService;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public PageResponse<EventResponse> list(Long userId, LocalDate from, LocalDate to, Pageable pageable) {
		User user = userService.getCurrent(userId);
		requireOrdered(from, to);
		return PageResponse.from(events.findOverlapping(user.getId(), from, to, pageable), EventResponse::from);
	}

	/** All events of an athlete, for callers that have already checked access (e.g. the coach view). */
	@Transactional(readOnly = true)
	public List<EventResponse> listAll(Long athleteId) {
		return events.findByUserIdOrderByStartDateAsc(athleteId).stream().map(EventResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public EventResponse get(Long userId, Long eventId) {
		return EventResponse.from(find(userId, eventId));
	}

	@Transactional
	public EventResponse create(Long userId, GoalRequests.CreateEvent request) {
		User user = userService.getCurrent(userId);
		requireOrdered(request.startDate(), request.endDate());
		TrainingEvent event = new TrainingEvent(user, request.name().trim(), request.type(), request.startDate(),
				request.endDate());
		event.setLocation(blankToNull(request.location()));
		return EventResponse.from(events.save(event));
	}

	@Transactional
	public EventResponse update(Long userId, Long eventId, GoalRequests.UpdateEvent request) {
		TrainingEvent event = find(userId, eventId);
		if (request.name() != null) {
			event.setName(request.name().trim());
		}
		if (request.type() != null) {
			event.setType(request.type());
		}
		if (request.location() != null) {
			event.setLocation(blankToNull(request.location().orElse(null)));
		}
		LocalDate start = request.startDate() != null ? request.startDate() : event.getStartDate();
		LocalDate end = request.endDate() != null ? request.endDate() : event.getEndDate();
		requireOrdered(start, end);
		event.setDates(start, end);
		return EventResponse.from(event);
	}

	@Transactional
	public void delete(Long userId, Long eventId) {
		events.delete(find(userId, eventId));
	}

	private TrainingEvent find(Long userId, Long eventId) {
		User user = userService.getCurrent(userId);
		return events.findByIdAndUserId(eventId, user.getId())
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "event-not-found", "Event not found."));
	}

	private static void requireOrdered(LocalDate start, LocalDate end) {
		if (start != null && end != null && end.isBefore(start)) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-date-range",
					"The end date must be on or after the start date.");
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
