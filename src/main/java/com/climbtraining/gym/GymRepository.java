package com.climbtraining.gym;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GymRepository extends JpaRepository<Gym, Long> {

	/** Current (unmerged) gyms whose name or city matches the lower-case LIKE pattern. */
	@Query("""
			select g from Gym g where g.mergedInto is null
			  and (lower(g.name) like :pattern or lower(g.city) like :pattern)
			order by g.name, g.city, g.id""")
	Page<Gym> search(@Param("pattern") String pattern, Pageable pageable);

	@Query("select g from Gym g where g.mergedInto is null and lower(g.city) = lower(:city)")
	List<Gym> findCurrentInCity(@Param("city") String city);

	/** Merging re-points references held by other modules; native so this package needn't know them. */
	@Modifying
	@Query(value = "update actual_session set gym_id = :target where gym_id = :source", nativeQuery = true)
	int repointActualSessions(@Param("source") Long source, @Param("target") Long target);

	@Modifying
	@Query(value = "update climb set gym_id = :target where gym_id = :source", nativeQuery = true)
	int repointClimbs(@Param("source") Long source, @Param("target") Long target);

}
