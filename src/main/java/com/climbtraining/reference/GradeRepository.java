package com.climbtraining.reference;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GradeRepository extends JpaRepository<Grade, Long> {

	List<Grade> findBySystemIdOrderBySortOrderAsc(Long systemId);

	@Query("select g from Grade g join fetch g.system where g.id = :id")
	Optional<Grade> findWithSystemById(@Param("id") Long id);

}
