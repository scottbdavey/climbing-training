package com.climbtraining.reference;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

	List<Equipment> findAllByOrderByNameAsc();

	List<Equipment> findByCodeIn(Collection<String> codes);

	Optional<Equipment> findByCode(String code);

}
