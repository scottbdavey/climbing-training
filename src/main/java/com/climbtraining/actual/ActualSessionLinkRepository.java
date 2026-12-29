package com.climbtraining.actual;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActualSessionLinkRepository extends JpaRepository<ActualSessionLink, Long> {

	Optional<ActualSessionLink> findByScheduledSessionId(Long scheduledSessionId);

}
