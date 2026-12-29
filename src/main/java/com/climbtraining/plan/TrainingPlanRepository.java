package com.climbtraining.plan;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingPlanRepository extends JpaRepository<TrainingPlan, Long> {

	Page<TrainingPlan> findByOwnerIdOrderByCreatedAtDesc(Long ownerId, Pageable pageable);

}
