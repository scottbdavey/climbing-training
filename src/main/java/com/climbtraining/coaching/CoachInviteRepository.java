package com.climbtraining.coaching;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CoachInviteRepository extends JpaRepository<CoachInvite, Long> {

	Optional<CoachInvite> findByInviteCodeHash(String inviteCodeHash);

	@Query(value = """
			select i from CoachInvite i join fetch i.inviter
			where i.inviter.id = :userId order by i.createdAt desc""",
			countQuery = "select count(i) from CoachInvite i where i.inviter.id = :userId")
	Page<CoachInvite> findOutgoing(@Param("userId") Long userId, Pageable pageable);

	/** Mirrors {@link CoachInvite#isAddressedTo}: by user, or by verified email for pre-registration invites. */
	@Query(value = """
			select i from CoachInvite i join fetch i.inviter left join i.inviteeUser u
			where u.id = :userId
			   or (u is null and :emailVerified = true and i.inviteeEmail = :email)
			order by i.createdAt desc""",
			countQuery = """
			select count(i) from CoachInvite i left join i.inviteeUser u
			where u.id = :userId
			   or (u is null and :emailVerified = true and i.inviteeEmail = :email)""")
	Page<CoachInvite> findIncoming(@Param("userId") Long userId, @Param("email") String email,
			@Param("emailVerified") boolean emailVerified, Pageable pageable);

	@Query("""
			select count(i) > 0 from CoachInvite i
			where i.inviter.id = :inviterId and i.direction = :direction and i.inviteeEmail = :email
			  and i.status = com.climbtraining.coaching.InviteStatus.PENDING and i.expiresAt > :now""")
	boolean existsPendingTo(@Param("inviterId") Long inviterId, @Param("direction") InviteDirection direction,
			@Param("email") String email, @Param("now") Instant now);

}
