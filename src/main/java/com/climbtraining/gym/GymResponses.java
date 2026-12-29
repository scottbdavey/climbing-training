package com.climbtraining.gym;

import com.climbtraining.user.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class GymResponses {

	private GymResponses() {
	}

	public record GymSummary(Long id, String name, String city, String country) {

		public static GymSummary from(Gym gym) {
			return gym == null ? null : new GymSummary(gym.getId(), gym.getName(), gym.getCity(), gym.getCountry());
		}

	}

	public record GymEquipmentResponse(String code, String name, String notes) {

	}

	public record CircuitGradeResponse(String colour, BigDecimal minNormalized, BigDecimal maxNormalized,
			BigDecimal midpoint) {

	}

	/** {@code requestedId} differs from {@code id} when the requested gym was merged into this one. */
	public record GymDetail(Long id, Long requestedId, String name, String city, String country,
			List<GymEquipmentResponse> equipment, List<CircuitGradeResponse> circuitGrades) {

		static GymDetail from(Gym gym, Long requestedId) {
			return new GymDetail(gym.getId(), requestedId, gym.getName(), gym.getCity(), gym.getCountry(),
					gym.getEquipment()
						.stream()
						.map(e -> new GymEquipmentResponse(e.getEquipment().getCode(), e.getEquipment().getName(),
								e.getNotes()))
						.toList(),
					gym.getCircuitGrades()
						.stream()
						.map(c -> new CircuitGradeResponse(c.getColour(), c.getMinNormalized(), c.getMaxNormalized(),
								c.getMidpoint()))
						.toList());
		}

	}

	/** People who have since deleted their account appear as "Former user". */
	public record Actor(Long id, String displayName) {

		static Actor from(User user) {
			return user == null || !user.isActive() ? new Actor(null, "Former user")
					: new Actor(user.getId(), user.getDisplayName());
		}

	}

	public record AuditEntryResponse(Long id, GymAuditAction action, Actor actor, Map<String, Object> before,
			Map<String, Object> after, Instant createdAt) {

		static AuditEntryResponse from(GymAuditEntry entry) {
			return new AuditEntryResponse(entry.getId(), entry.getAction(), Actor.from(entry.getActor()),
					entry.getBefore(), entry.getAfter(), entry.getCreatedAt());
		}

	}

	public record MyGym(GymSummary gym, boolean primary) {

	}

	public record MyEquipment(Long id, String code, String name, EquipmentLocation location, String notes) {

		static MyEquipment from(UserEquipment e) {
			return new MyEquipment(e.getId(), e.getEquipment().getCode(), e.getEquipment().getName(),
					e.getLocation(), e.getNotes());
		}

	}

}
