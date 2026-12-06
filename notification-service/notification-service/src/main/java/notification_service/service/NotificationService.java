package notification_service.service;

import notification_service.dto.NotificationResponse;
import notification_service.entity.Notification;
import notification_service.event.PaymentCompletedEvent;
import notification_service.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class NotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final EmailService emailService;

    public NotificationService(NotificationRepository notificationRepository,
                               EmailService emailService) {
        this.notificationRepository = notificationRepository;
        this.emailService = emailService;
    }

    @Transactional
    public void handlePaymentCompleted(PaymentCompletedEvent event) {

        // ---- IDEMPOTENCY LAYER 1 ----
        if (notificationRepository.existsByEventId(event.getEventId())) {
            log.info("Event {} already processed, skipping", event.getEventId());
            return;
        }

        Notification notification = new Notification();
        notification.setEventId(event.getEventId());
        notification.setReferenceId(event.getReferenceId());
        notification.setRecipient(event.getInitiatedBy());
        notification.setChannel("EMAIL");
        notification.setSubject(buildSubject(event));
        notification.setBody(buildBody(event));
        notification.setStatus("PENDING");
        notification.setCreatedAt(LocalDateTime.now());

        try {
            notification = notificationRepository.saveAndFlush(notification);
        } catch (DataIntegrityViolationException exception) {
            // ---- IDEMPOTENCY LAYER 2 ----
            // Two consumer threads got the same event concurrently.
            // The UNIQUE constraint on event_id stopped the duplicate.
            log.warn("Duplicate event {} blocked by UNIQUE constraint",
                    event.getEventId());
            return;
        }

        try {
            emailService.send(
                    notification.getRecipient(),
                    notification.getSubject(),
                    notification.getBody()
            );
            notification.setStatus("SENT");
            notification.setSentAt(LocalDateTime.now());

        } catch (Exception exception) {
            log.error("Email failed for event {}: {}",
                    event.getEventId(), exception.getMessage());
            notification.setStatus("FAILED");
            notification.setFailureReason(truncate(exception.getMessage()));

            // Rethrow so Kafka retries this message
            throw new RuntimeException("Email delivery failed", exception);
        }

        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(String recipient) {
        return notificationRepository
                .findByRecipientOrderByCreatedAtDesc(recipient)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private String buildSubject(PaymentCompletedEvent event) {
        return "Payment of " + event.getAmount() + " completed";
    }

    private String buildBody(PaymentCompletedEvent event) {
        return "Your payment has been processed successfully.\n\n"
                + "Reference: " + event.getReferenceId() + "\n"
                + "From account: " + event.getFromAccount() + "\n"
                + "To account: " + event.getToAccount() + "\n"
                + "Amount: " + event.getAmount() + "\n"
                + "Time: " + event.getOccurredAt() + "\n\n"
                + "FinCore Banking";
    }

    private String truncate(String text) {
        if (text == null) return null;
        return text.length() > 250 ? text.substring(0, 250) : text;
    }

    private NotificationResponse toResponse(Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setEventId(notification.getEventId());
        response.setReferenceId(notification.getReferenceId());
        response.setRecipient(notification.getRecipient());
        response.setChannel(notification.getChannel());
        response.setSubject(notification.getSubject());
        response.setBody(notification.getBody());
        response.setStatus(notification.getStatus());
        response.setFailureReason(notification.getFailureReason());
        response.setCreatedAt(notification.getCreatedAt());
        response.setSentAt(notification.getSentAt());
        return response;
    }
}