package com.climbtraining.gym;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserGymRepository extends JpaRepository<UserGym, Long> {

	List<UserGym> findByUserIdOrderByPrimaryDescIdAsc(Long userId);

	Optional<UserGym> findByUserIdAndGymId(Long userId, Long gymId);

	List<UserGym> findByGymId(Long gymId);

	Optional<UserGym> findByUserIdAndPrimaryTrue(Long userId);

}
