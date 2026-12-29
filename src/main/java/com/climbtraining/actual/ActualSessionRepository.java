package com.climbtraining.actual;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActualSessionRepository extends JpaRepository<ActualSession, Long> {

	/** Newest first; {@code from}/{@code to} are inclusive local dates. */
	@Query("""
			select a from ActualSession a where a.athlete.id = :athleteId
			  and a.localDate >= :from and a.localDate <= :to
			order by a.localDate desc, a.startedAt desc""")
	Page<ActualSession> findForAthlete(@Param("athleteId") Long athleteId, @Param("from") LocalDate from,
			@Param("to") LocalDate to, Pageable pageable);

}
