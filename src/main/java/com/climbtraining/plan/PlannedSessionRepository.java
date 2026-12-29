package com.climbtraining.plan;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlannedSessionRepository extends JpaRepository<PlannedSession, Long> {

	/** Active sessions by {@code authorId} in {@code athleteId}'s plans dated on or after {@code from}. */
	@Query("""
			select s from PlannedSession s join s.scheduled sc join s.week w join w.phase ph join ph.plan p
			where s.author.id = :authorId and p.owner.id = :athleteId
			  and s.status = com.climbtraining.plan.SessionStatus.ACTIVE and sc.scheduledDate >= :from""")
	List<PlannedSession> findActiveFromDate(@Param("authorId") Long authorId, @Param("athleteId") Long athleteId,
			@Param("from") LocalDate from);

}
