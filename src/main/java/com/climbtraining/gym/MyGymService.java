package com.climbtraining.gym;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.gym.GymResponses.MyEquipment;
import com.climbtraining.gym.GymResponses.MyGym;
import com.climbtraining.reference.Equipment;
import com.climbtraining.reference.EquipmentRepository;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The gyms a user climbs at and the equipment they own (SPEC §4.9). Together they say what kit is available
 * to an athlete, which substitutions build on (§5).
 */
@Service
public class MyGymService {

	private final UserService userService;

	private final UserGymRepository userGyms;

	private final UserEquipmentRepository userEquipment;

	private final GymService gyms;

	private final EquipmentRepository equipment;

	public MyGymService(UserService userService, UserGymRepository userGyms, UserEquipmentRepository userEquipment,
			GymService gyms, EquipmentRepository equipment) {
		this.userService = userService;
		this.userGyms = userGyms;
		this.userEquipment = userEquipment;
		this.gyms = gyms;
		this.equipment = equipment;
	}

	@Transactional(readOnly = true)
	public List<MyGym> gyms(Long userId) {
		return userGyms.findByUserIdOrderByPrimaryDescIdAsc(userId)
			.stream()
			.map(m -> new MyGym(GymSummary.from(m.getGym()), m.isPrimary()))
			.toList();
	}

	/** Adding a gym already listed just updates whether it's primary. Making one primary demotes the other. */
	@Transactional
	public List<MyGym> addGym(Long userId, GymRequests.AddMyGym request) {
		User user = userService.getCurrent(userId);
		Gym gym = gyms.findCurrent(request.gymId());
		boolean primary = Boolean.TRUE.equals(request.primary());
		if (primary) {
			userGyms.findByUserIdAndPrimaryTrue(user.getId()).ifPresent(current -> {
				current.setPrimary(false);
				userGyms.flush();
			});
		}
		UserGym membership = userGyms.findByUserIdAndGymId(user.getId(), gym.getId())
			.orElseGet(() -> userGyms.save(new UserGym(user, gym, false)));
		membership.setPrimary(primary || membership.isPrimary());
		userGyms.flush();
		return gyms(user.getId());
	}

	@Transactional
	public void removeGym(Long userId, Long gymId) {
		UserGym membership = userGyms.findByUserIdAndGymId(userId, gymId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "gym-not-found", "You haven't added that gym."));
		userGyms.delete(membership);
	}

	@Transactional(readOnly = true)
	public List<MyEquipment> equipment(Long userId) {
		return userEquipment.findByUserIdOrderByIdAsc(userId).stream().map(MyEquipment::from).toList();
	}

	@Transactional
	public List<MyEquipment> addEquipment(Long userId, GymRequests.AddMyEquipment request) {
		User user = userService.getCurrent(userId);
		Equipment item = equipment.findByCode(request.equipment().trim())
			.orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "unknown-equipment",
					"Unknown equipment: " + request.equipment()));
		if (userEquipment.existsByUserIdAndEquipmentIdAndLocation(user.getId(), item.getId(), request.location())) {
			throw new ApiException(HttpStatus.CONFLICT, "equipment-exists",
					"You already have " + item.getName() + " listed there.");
		}
		String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
		userEquipment.saveAndFlush(new UserEquipment(user, item, request.location(), notes));
		return equipment(user.getId());
	}

	@Transactional
	public void removeEquipment(Long userId, Long userEquipmentId) {
		userEquipment.delete(userEquipment.findByIdAndUserId(userEquipmentId, userId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "equipment-not-found", "Equipment not found.")));
	}

}
