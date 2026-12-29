package com.climbtraining.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, Long> {

	Optional<OneTimeToken> findByTokenHashAndPurpose(String tokenHash, OneTimeTokenPurpose purpose);

	/** Invalidates outstanding tokens so only the most recently issued one works. */
	@Modifying
	@Query("""
			update OneTimeToken t set t.usedAt = :now
			where t.user.id = :userId and t.purpose = :purpose and t.usedAt is null""")
	int invalidateOutstanding(@Param("userId") Long userId, @Param("purpose") OneTimeTokenPurpose purpose,
			@Param("now") Instant now);

}
