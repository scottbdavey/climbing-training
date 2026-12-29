package com.climbtraining.coaching;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CoachClientRepository extends JpaRepository<CoachClient, Long> {

	@Query("""
			select count(r) > 0 from CoachClient r
			where r.coach.id = :coachId and r.client.id = :clientId
			  and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE""")
	boolean existsActive(@Param("coachId") Long coachId, @Param("clientId") Long clientId);

	@Query("""
			select count(r) > 0 from CoachClient r
			where r.coach.id = :coachId and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE""")
	boolean hasActiveClients(@Param("coachId") Long coachId);

	@Query(value = """
			select r from CoachClient r join fetch r.coach
			where r.client.id = :clientId and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE
			order by r.startedAt desc""",
			countQuery = """
			select count(r) from CoachClient r
			where r.client.id = :clientId and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE""")
	Page<CoachClient> findActiveCoaches(@Param("clientId") Long clientId, Pageable pageable);

	@Query(value = """
			select r from CoachClient r join fetch r.client
			where r.coach.id = :coachId and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE
			order by r.startedAt desc""",
			countQuery = """
			select count(r) from CoachClient r
			where r.coach.id = :coachId and r.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE""")
	Page<CoachClient> findActiveClients(@Param("coachId") Long coachId, Pageable pageable);

	@Query("""
			select cc.coach.id from CoachClient cc
			where cc.client.id = :clientId and cc.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE""")
	List<Long> findActiveCoachIds(@Param("clientId") Long clientId);

}
