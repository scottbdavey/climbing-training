package com.climbtraining.exercise;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExerciseRepository extends JpaRepository<Exercise, Long> {

	/**
	 * Searchable exercises for {@code userId}: global ones plus their own private ones, excluding deleted.
	 * {@code namePattern} is a lower-case LIKE pattern with {@code \} as the escape character.
	 */
	@Query("""
			select e from Exercise e left join e.owner o
			where e.deletedAt is null
			  and (e.visibility = com.climbtraining.exercise.ExerciseVisibility.GLOBAL or o.id = :userId)
			  and (:category is null or e.category = :category)
			  and (:namePattern is null or lower(e.name) like :namePattern escape '\\')
			  and (:adaptation is null or exists (
			        select 1 from Exercise ea_e join ea_e.adaptations ea
			        where ea_e = e and ea.adaptation.code = :adaptation))
			  and (:equipment is null or exists (
			        select 1 from Exercise eq_e join eq_e.equipment eq
			        where eq_e = e and eq.equipment.code = :equipment))
			order by e.name, e.id""")
	Page<Exercise> search(@Param("userId") Long userId, @Param("category") ExerciseCategory category,
			@Param("namePattern") String namePattern, @Param("adaptation") String adaptation,
			@Param("equipment") String equipment, Pageable pageable);

	/**
	 * Whether a private exercise is used in a plan the viewer can read: one they own as the athlete, or one
	 * owned by an athlete they actively coach (SPEC §6.1).
	 */
	@Query("""
			select count(p) > 0 from ExercisePrescription p
			  join p.session s join s.week w join w.phase ph join ph.plan pl
			where p.exercise.id = :exerciseId
			  and (pl.owner.id = :viewerId or exists (
			        select 1 from CoachClient cc
			        where cc.coach.id = :viewerId and cc.client = pl.owner
			          and cc.status = com.climbtraining.coaching.RelationshipStatus.ACTIVE))""")
	boolean isReferencedInPlanVisibleTo(@Param("exerciseId") Long exerciseId, @Param("viewerId") Long viewerId);

	@Query("""
			select count(e) > 0 from Exercise e
			where e.slug = :slug and e.visibility = com.climbtraining.exercise.ExerciseVisibility.GLOBAL""")
	boolean globalSlugExists(@Param("slug") String slug);

	@Query("""
			select count(e) > 0 from Exercise e
			where e.slug = :slug and e.owner.id = :ownerId
			  and e.visibility = com.climbtraining.exercise.ExerciseVisibility.PRIVATE""")
	boolean privateSlugExists(@Param("ownerId") Long ownerId, @Param("slug") String slug);

	/**
	 * Undeleted exercises other than {@code excludeId} with a PRIMARY emphasis on any of {@code adaptations},
	 * that are global or owned by one of {@code ownerIds}: substitution candidates (SPEC §5).
	 */
	@Query("""
			select distinct e from Exercise e left join e.owner o join e.adaptations a
			where e.deletedAt is null and e.id <> :excludeId
			  and (e.visibility = com.climbtraining.exercise.ExerciseVisibility.GLOBAL or o.id in :ownerIds)
			  and a.emphasis = com.climbtraining.exercise.AdaptationEmphasis.PRIMARY
			  and a.adaptation.code in :adaptations""")
	List<Exercise> findSharingPrimaryAdaptation(@Param("excludeId") Long excludeId,
			@Param("adaptations") Collection<String> adaptations, @Param("ownerIds") Collection<Long> ownerIds);

}
