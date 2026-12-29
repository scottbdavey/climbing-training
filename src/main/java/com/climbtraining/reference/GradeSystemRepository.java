package com.climbtraining.reference;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeSystemRepository extends JpaRepository<GradeSystem, Long> {

	List<GradeSystem> findAllByOrderByIdAsc();

	Optional<GradeSystem> findByCode(String code);

}
