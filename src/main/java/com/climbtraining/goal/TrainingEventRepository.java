package com.climbtraining.goal;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainingEventRepository extends JpaRepository<TrainingEvent, Long> {

	Optional<TrainingEvent> findByIdAndUserId(Long id, Long userId);

	/** Events overlapping [from, to]; either bound may be null for an open range. */
	@Query("""
			select e from TrainingEvent e
			where e.user.id = :userId
			  and (cast(:from as LocalDate) is null or e.endDate >= :from)
			  and (cast(:to as LocalDate) is null or e.startDate <= :to)
			order by e.startDate, e.id""")
	Page<TrainingEvent> findOverlapping(@Param("userId") Long userId, @Param("from") LocalDate from,
			@Param("to") LocalDate to, Pageable pageable);

	List<TrainingEvent> findByUserIdOrderByStartDateAsc(Long userId);

}
