package com.climbtraining.plan;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduledSessionRepository extends JpaRepository<ScheduledSession, Long> {

	/** The athlete's sessions across all plans from {@code from} to {@code to} inclusive, minus cancellations. */
	@Query("""
			select sc from ScheduledSession sc join fetch sc.plannedSession s join fetch s.week w
			  join fetch w.phase ph join fetch ph.plan p left join fetch s.author left join fetch sc.movedBy
			where sc.athlete.id = :athleteId and sc.scheduledDate between :from and :to
			  and sc.status <> com.climbtraining.plan.ScheduledStatus.CANCELLED
			order by sc.scheduledDate, sc.scheduledTime nulls last, sc.id""")
	List<ScheduledSession> findCalendar(@Param("athleteId") Long athleteId, @Param("from") LocalDate from,
			@Param("to") LocalDate to);

	/** The athlete's still-scheduled, active sessions from {@code from} to {@code to}: candidates for linking. */
	@Query("""
			select sc from ScheduledSession sc join fetch sc.plannedSession s join fetch s.week w
			  left join fetch s.author
			where sc.athlete.id = :athleteId and sc.scheduledDate between :from and :to
			  and sc.status = com.climbtraining.plan.ScheduledStatus.SCHEDULED
			  and s.status = com.climbtraining.plan.SessionStatus.ACTIVE
			order by sc.scheduledDate, sc.scheduledTime nulls last, sc.id""")
	List<ScheduledSession> findLinkCandidates(@Param("athleteId") Long athleteId, @Param("from") LocalDate from,
			@Param("to") LocalDate to);

}
