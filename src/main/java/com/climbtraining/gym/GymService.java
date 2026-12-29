package com.climbtraining.gym;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.gym.GymResponses.AuditEntryResponse;
import com.climbtraining.gym.GymResponses.GymDetail;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.reference.Equipment;
import com.climbtraining.reference.EquipmentRepository;
import com.climbtraining.user.SystemRole;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User-contributed gyms with open editing (SPEC §4.9). Every change is audited with before/after state so an
 * admin can revert it; admins also merge duplicates. Requests for a merged gym get the gym it merged into.
 */
@Service
public class GymService {

	private static final Set<String> FILLER_WORDS = Set.of("the", "climbing", "bouldering", "centre", "center",
			"gym", "wall", "walls");

	private final UserService userService;

	private final GymRepository gyms;

	private final GymAuditRepository audit;

	private final UserGymRepository userGyms;

	private final EquipmentRepository equipment;

	public GymService(UserService userService, GymRepository gyms, GymAuditRepository audit,
			UserGymRepository userGyms, EquipmentRepository equipment) {
		this.userService = userService;
		this.gyms = gyms;
		this.audit = audit;
		this.userGyms = userGyms;
		this.equipment = equipment;
	}

	@Transactional(readOnly = true)
	public PageResponse<GymSummary> search(String q, Pageable pageable) {
		String pattern = q == null || q.isBlank() ? "%" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
		return PageResponse.from(gyms.search(pattern, pageable), GymSummary::from);
	}

	/**
	 * Refuses with {@code 409 possible-duplicate} (listing {@code candidates}) when a gym with a similar name
	 * exists in the same city, unless {@code force}.
	 */
	@Transactional
	public GymDetail create(Long userId, GymRequests.CreateGym request, boolean force) {
		User user = userService.getCurrent(userId);
		String name = request.name().trim();
		String city = request.city().trim();
		if (!force) {
			List<GymSummary> similar = gyms.findCurrentInCity(city)
				.stream()
				.filter(g -> similarNames(g.getName(), name))
				.map(GymSummary::from)
				.toList();
			if (!similar.isEmpty()) {
				throw new ApiException(HttpStatus.CONFLICT, "possible-duplicate",
						"A similar gym already exists in " + city + ". Use it, or create anyway with force=true.",
						Map.of("candidates", similar));
			}
		}
		Gym gym = gyms.saveAndFlush(new Gym(name, city, request.country().trim(), user));
		record(gym, user, GymAuditAction.CREATED, null, details(gym));
		return GymDetail.from(gym, gym.getId());
	}

	@Transactional(readOnly = true)
	public GymDetail get(Long gymId) {
		Gym requested = find(gymId);
		return GymDetail.from(requested.current(), gymId);
	}

	@Transactional
	public GymDetail update(Long userId, Long gymId, GymRequests.UpdateGym request) {
		User user = userService.getCurrent(userId);
		Gym gym = find(gymId).current();
		Map<String, Object> before = details(gym);
		if (request.name() != null) {
			gym.setName(request.name().trim());
		}
		if (request.city() != null) {
			gym.setCity(request.city().trim());
		}
		if (request.country() != null) {
			gym.setCountry(request.country().trim());
		}
		Map<String, Object> after = details(gym);
		if (!before.equals(after)) {
			record(gym, user, GymAuditAction.UPDATED, before, after);
		}
		gyms.flush();
		return GymDetail.from(gym, gymId);
	}

	@Transactional
	public GymDetail addEquipment(Long userId, Long gymId, GymRequests.AddGymEquipment request) {
		User user = userService.getCurrent(userId);
		Gym gym = find(gymId).current();
		Equipment item = findEquipment(request.equipment());
		String notes = blankToNull(request.notes());
		var existing = gym.findEquipment(item.getCode());
		Map<String, Object> before = existing.map(e -> equipmentState(item.getCode(), e.getNotes())).orElse(null);
		if (existing.isPresent()) {
			existing.get().setNotes(notes);
		}
		else {
			gym.addEquipment(item, notes, user);
		}
		record(gym, user, GymAuditAction.EQUIPMENT_ADDED, before, equipmentState(item.getCode(), notes));
		gyms.flush();
		return GymDetail.from(gym, gymId);
	}

	@Transactional
	public GymDetail removeEquipment(Long userId, Long gymId, String code) {
		User user = userService.getCurrent(userId);
		Gym gym = find(gymId).current();
		GymEquipment item = gym.findEquipment(code)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "gym-equipment-not-found",
					"This gym doesn't list '" + code + "'."));
		gym.removeEquipment(item);
		record(gym, user, GymAuditAction.EQUIPMENT_REMOVED, equipmentState(code, item.getNotes()), null);
		gyms.flush();
		return GymDetail.from(gym, gymId);
	}

	@Transactional
	public GymDetail replaceCircuit(Long userId, Long gymId, GymRequests.CircuitGrades request) {
		User user = userService.getCurrent(userId);
		Gym gym = find(gymId).current();
		Set<String> colours = new HashSet<>();
		List<GymCircuitGrade.Spec> specs = new ArrayList<>();
		for (GymRequests.CircuitGrade grade : request.grades()) {
			String colour = grade.colour().trim();
			if (!colours.add(colour.toLowerCase(Locale.ROOT))) {
				throw unprocessable("duplicate-colour", "'" + colour + "' is listed more than once.");
			}
			if (grade.minNormalized().compareTo(grade.maxNormalized()) > 0) {
				throw unprocessable("invalid-range", "'" + colour + "': minNormalized is above maxNormalized.");
			}
			specs.add(new GymCircuitGrade.Spec(colour, grade.minNormalized(), grade.maxNormalized()));
		}
		Map<String, Object> before = circuitState(gym);
		gym.replaceCircuit(specs);
		gyms.flush();
		record(gym, user, GymAuditAction.CIRCUIT_UPDATED, before, circuitState(gym));
		return GymDetail.from(gym, gymId);
	}

	@Transactional(readOnly = true)
	public List<AuditEntryResponse> audit(Long gymId) {
		Gym gym = find(gymId);
		return audit.findByGymIdOrderByCreatedAtDescIdDesc(gym.getId())
			.stream()
			.map(AuditEntryResponse::from)
			.toList();
	}

	// Admin ------------------------------------------------------------------------------------------------

	/**
	 * Re-points users, actual sessions and climbs to {@code targetId}, unions equipment, keeps the target's
	 * circuit (adding colours it lacks) and marks the source merged. Primary-gym flags are kept.
	 */
	@Transactional
	public GymDetail merge(Long userId, Long gymId, Long targetId) {
		User admin = requireAdmin(userId);
		Gym source = find(gymId);
		Gym target = find(targetId);
		if (source.isMerged() || target.isMerged()) {
			throw new ApiException(HttpStatus.CONFLICT, "gym-merged", "Merged gyms can't be merged again.");
		}
		if (source.sameAs(target)) {
			throw unprocessable("merge-into-self", "A gym can't be merged into itself.");
		}
		Map<String, Object> targetBefore = fullState(target);
		for (UserGym membership : userGyms.findByGymId(source.getId())) {
			var existing = userGyms.findByUserIdAndGymId(membership.getUser().getId(), target.getId());
			if (existing.isPresent()) {
				if (membership.isPrimary()) {
					userGyms.delete(membership);
					userGyms.flush();
					existing.get().setPrimary(true);
				}
				else {
					userGyms.delete(membership);
				}
			}
			else {
				membership.setGym(target);
			}
		}
		for (GymEquipment item : source.getEquipment()) {
			if (target.findEquipment(item.getEquipment().getCode()).isEmpty()) {
				target.addEquipment(item.getEquipment(), item.getNotes(), admin);
			}
		}
		Set<String> colours = new HashSet<>();
		target.getCircuitGrades().forEach(c -> colours.add(c.getColour().toLowerCase(Locale.ROOT)));
		List<GymCircuitGrade.Spec> circuit = new ArrayList<>(
				target.getCircuitGrades().stream().map(GymCircuitGrade::spec).toList());
		source.getCircuitGrades()
			.stream()
			.filter(c -> colours.add(c.getColour().toLowerCase(Locale.ROOT)))
			.forEach(c -> circuit.add(c.spec()));
		target.replaceCircuit(circuit);
		source.mergeInto(target);
		gyms.flush();
		gyms.repointActualSessions(source.getId(), target.getId());
		gyms.repointClimbs(source.getId(), target.getId());
		record(source, admin, GymAuditAction.MERGED, null, Map.of("mergedInto", target.getId()));
		record(target, admin, GymAuditAction.MERGED, targetBefore, fullState(target));
		return GymDetail.from(target, gymId);
	}

	/** Applies an entry's {@code before} state; the revert is itself audited. */
	@Transactional
	@SuppressWarnings("unchecked")
	public GymDetail revert(Long userId, Long gymId, Long entryId) {
		User admin = requireAdmin(userId);
		Gym gym = find(gymId);
		if (gym.isMerged()) {
			throw new ApiException(HttpStatus.CONFLICT, "gym-merged",
					"This gym has been merged; revert on the target.");
		}
		GymAuditEntry entry = audit.findByIdAndGymId(entryId, gym.getId())
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "audit-entry-not-found",
					"Audit entry not found."));
		Map<String, Object> before = fullState(gym);
		Map<String, Object> state = entry.getBefore();
		switch (entry.getAction()) {
			case UPDATED -> {
				gym.setName((String) state.get("name"));
				gym.setCity((String) state.get("city"));
				gym.setCountry((String) state.get("country"));
			}
			case EQUIPMENT_ADDED -> {
				String code = (String) entry.getAfter().get("equipment");
				if (state == null) {
					gym.findEquipment(code).ifPresent(gym::removeEquipment);
				}
				else {
					gym.findEquipment(code).ifPresent(e -> e.setNotes((String) state.get("notes")));
				}
			}
			case EQUIPMENT_REMOVED -> {
				String code = (String) state.get("equipment");
				if (gym.findEquipment(code).isEmpty()) {
					gym.addEquipment(findEquipment(code), (String) state.get("notes"), admin);
				}
			}
			case CIRCUIT_UPDATED -> {
				List<Map<String, Object>> grades = (List<Map<String, Object>>) state.get("grades");
				gym.replaceCircuit(grades.stream()
					.map(g -> new GymCircuitGrade.Spec((String) g.get("colour"), decimal(g.get("minNormalized")),
							decimal(g.get("maxNormalized"))))
					.toList());
			}
			default -> throw new ApiException(HttpStatus.CONFLICT, "not-revertible",
					entry.getAction() + " entries can't be reverted.");
		}
		gyms.flush();
		Map<String, Object> after = new LinkedHashMap<>(fullState(gym));
		after.put("revertedEntryId", entry.getId());
		record(gym, admin, GymAuditAction.REVERTED, before, after);
		return GymDetail.from(gym, gymId);
	}

	// Helpers ---------------------------------------------------------------------------------------------

	/** Resolves a gym for other modules (actual sessions, climbs): merged gyms resolve to their target. */
	@Transactional(readOnly = true)
	public Gym findCurrent(Long gymId) {
		return gyms.findById(gymId)
			.map(Gym::current)
			.orElseThrow(() -> unprocessable("unknown-gym", "Gym " + gymId + " does not exist."));
	}

	private Gym find(Long gymId) {
		return gyms.findById(gymId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "gym-not-found", "Gym not found."));
	}

	private Equipment findEquipment(String code) {
		return equipment.findByCode(code.trim())
			.orElseThrow(() -> unprocessable("unknown-equipment", "Unknown equipment: " + code));
	}

	private User requireAdmin(Long userId) {
		User user = userService.getCurrent(userId);
		if (user.getSystemRole() != SystemRole.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "admin-only", "Only administrators can do this.");
		}
		return user;
	}

	private void record(Gym gym, User actor, GymAuditAction action, Map<String, Object> before,
			Map<String, Object> after) {
		audit.save(new GymAuditEntry(gym, actor, action, before, after));
	}

	private static Map<String, Object> details(Gym gym) {
		Map<String, Object> state = new LinkedHashMap<>();
		state.put("name", gym.getName());
		state.put("city", gym.getCity());
		state.put("country", gym.getCountry());
		return state;
	}

	private static Map<String, Object> equipmentState(String code, String notes) {
		Map<String, Object> state = new LinkedHashMap<>();
		state.put("equipment", code);
		state.put("notes", notes);
		return state;
	}

	private static Map<String, Object> circuitState(Gym gym) {
		return Map.of("grades", gym.getCircuitGrades().stream().map(c -> {
			Map<String, Object> grade = new LinkedHashMap<>();
			grade.put("colour", c.getColour());
			grade.put("minNormalized", c.getMinNormalized());
			grade.put("maxNormalized", c.getMaxNormalized());
			return grade;
		}).toList());
	}

	private static Map<String, Object> fullState(Gym gym) {
		Map<String, Object> state = details(gym);
		state.put("equipment", gym.getEquipment().stream().map(e -> e.getEquipment().getCode()).toList());
		state.putAll(circuitState(gym));
		return state;
	}

	/**
	 * Names match when, ignoring case, punctuation and filler words like "climbing" or "centre", they are
	 * equal, one contains the other, or they differ by at most two letters.
	 */
	static boolean similarNames(String a, String b) {
		String x = normalize(a);
		String y = normalize(b);
		if (x.isEmpty() || y.isEmpty()) {
			return x.equals(y);
		}
		return x.equals(y) || (Math.min(x.length(), y.length()) >= 3 && (x.contains(y) || y.contains(x)))
				|| levenshtein(x, y) <= 2;
	}

	private static String normalize(String name) {
		StringBuilder out = new StringBuilder();
		for (String word : name.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
			if (!word.isEmpty() && !FILLER_WORDS.contains(word)) {
				out.append(word);
			}
		}
		return out.toString();
	}

	private static int levenshtein(String a, String b) {
		int[] previous = new int[b.length() + 1];
		int[] current = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) {
			previous[j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			current[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
			}
			int[] swap = previous;
			previous = current;
			current = swap;
		}
		return previous[b.length()];
	}

	private static BigDecimal decimal(Object value) {
		return value instanceof BigDecimal d ? d : new BigDecimal(value.toString());
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
