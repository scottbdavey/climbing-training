package com.climbtraining.climbing;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClimbRepository extends JpaRepository<Climb, Long> {

	/** Newest first; null filters are ignored. {@code q} is a lower-case LIKE pattern on name or crag. */
	@Query(value = """
			select c from Climb c join fetch c.grade g join fetch g.system
			where c.owner.id = :ownerId
			  and (:project is null or c.project = :project)
			  and (:discipline is null or c.discipline = :discipline)
			  and (lower(coalesce(c.name, '')) like :q or lower(coalesce(c.cragText, '')) like :q)
			order by c.createdAt desc, c.id desc""", countQuery = """
			select count(c) from Climb c
			where c.owner.id = :ownerId
			  and (:project is null or c.project = :project)
			  and (:discipline is null or c.discipline = :discipline)
			  and (lower(coalesce(c.name, '')) like :q or lower(coalesce(c.cragText, '')) like :q)""")
	Page<Climb> search(@Param("ownerId") Long ownerId, @Param("project") Boolean project,
			@Param("discipline") ClimbDiscipline discipline, @Param("q") String q, Pageable pageable);

	Optional<Climb> findByIdAndOwnerId(Long id, Long ownerId);

}
