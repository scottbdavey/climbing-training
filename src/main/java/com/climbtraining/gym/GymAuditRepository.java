package com.climbtraining.gym;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GymAuditRepository extends JpaRepository<GymAuditEntry, Long> {

	List<GymAuditEntry> findByGymIdOrderByCreatedAtDescIdDesc(Long gymId);

	Optional<GymAuditEntry> findByIdAndGymId(Long id, Long gymId);

}
