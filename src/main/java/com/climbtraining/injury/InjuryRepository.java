package com.climbtraining.injury;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InjuryRepository extends JpaRepository<Injury, Long> {

	@Query("select i from Injury i where i.user.id = :userId order by i.onsetDate desc, i.id desc")
	List<Injury> findForUser(@Param("userId") Long userId);

	Optional<Injury> findByIdAndUserId(Long id, Long userId);

	/** What one coach may see: everything shared with all coaches, plus injuries shared with them by name. */
	@Query("""
			select i from Injury i where i.user.id = :athleteId
			  and (i.visibility = com.climbtraining.injury.InjuryVisibility.ALL_COACHES
			       or exists (select 1 from Injury j join j.coaches c where j = i and c.id = :coachId))
			order by i.onsetDate desc, i.id desc""")
	List<Injury> findVisibleTo(@Param("athleteId") Long athleteId, @Param("coachId") Long coachId);

	/** Every active injury, hidden or not: safety filters (substitutions) must never miss one. */
	@Query("""
			select i from Injury i where i.user.id = :athleteId
			  and i.status = com.climbtraining.injury.InjuryStatus.ACTIVE""")
	List<Injury> findActive(@Param("athleteId") Long athleteId);

}
