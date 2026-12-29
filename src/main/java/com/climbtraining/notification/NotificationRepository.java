package com.climbtraining.notification;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	Page<Notification> findByRecipientIdOrderByCreatedAtDescIdDesc(Long recipientId, Pageable pageable);

	Page<Notification> findByRecipientIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(Long recipientId,
			Pageable pageable);

	long countByRecipientIdAndReadAtIsNull(Long recipientId);

	Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

	@Modifying
	@Query("update Notification n set n.readAt = :at where n.recipient.id = :recipientId and n.readAt is null")
	int markAllRead(@Param("recipientId") Long recipientId, @Param("at") Instant at);

}
