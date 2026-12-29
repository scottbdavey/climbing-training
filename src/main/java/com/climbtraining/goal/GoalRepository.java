package com.climbtraining.goal;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalRepository extends JpaRepository<Goal, Long> {

	Optional<Goal> findByIdAndUserId(Long id, Long userId);

	Page<Goal> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

	Page<Goal> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, GoalStatus status, Pageable pageable);

	List<Goal> findByUserIdOrderByCreatedAtDesc(Long userId);

}
