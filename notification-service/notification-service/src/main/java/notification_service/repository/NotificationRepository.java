package notification_service.repository;

import notification_service.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Idempotency check for the consumer
    Optional<Notification> findByEventId(String eventId);

    boolean existsByEventId(String eventId);

    // Notification history for one user, newest first
    List<Notification> findByRecipientOrderByCreatedAtDesc(String recipient);

    List<Notification> findByReferenceId(String referenceId);
}