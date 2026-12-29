package com.climbtraining.gym;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserEquipmentRepository extends JpaRepository<UserEquipment, Long> {

	List<UserEquipment> findByUserIdOrderByIdAsc(Long userId);

	Optional<UserEquipment> findByIdAndUserId(Long id, Long userId);

	boolean existsByUserIdAndEquipmentIdAndLocation(Long userId, Long equipmentId, EquipmentLocation location);

}
