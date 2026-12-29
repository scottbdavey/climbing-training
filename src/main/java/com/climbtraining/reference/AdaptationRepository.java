package com.climbtraining.reference;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdaptationRepository extends JpaRepository<Adaptation, Long> {

	List<Adaptation> findAllByOrderByNameAsc();

	List<Adaptation> findByCodeIn(Collection<String> codes);

}
