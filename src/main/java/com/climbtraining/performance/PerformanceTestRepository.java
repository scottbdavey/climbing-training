package com.climbtraining.performance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerformanceTestRepository extends JpaRepository<PerformanceTest, Long> {

	/** Newest first; {@code exerciseId} null means all exercises. */
	@Query("""
			select t from PerformanceTest t join fetch t.exercise
			where t.athlete.id = :athleteId and (:exerciseId is null or t.exercise.id = :exerciseId)
			order by t.testedOn desc, t.id desc""")
	List<PerformanceTest> findForAthlete(@Param("athleteId") Long athleteId, @Param("exerciseId") Long exerciseId);

}
