package com.climbtraining.coaching;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoachSpecialityRepository extends JpaRepository<CoachSpeciality, Long> {

	List<CoachSpeciality> findAllByOrderByNameAsc();

	List<CoachSpeciality> findByCodeIn(Collection<String> codes);

}
