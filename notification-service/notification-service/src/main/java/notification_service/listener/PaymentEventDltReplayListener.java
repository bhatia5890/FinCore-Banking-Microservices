
package notification_service.listener;

import notification_service.event.PaymentCompletedEvent;
import notification_service.service.NotificationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventDltReplayListener {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentEventDltReplayListener.class);

    private final NotificationService notificationService;

    public PaymentEventDltReplayListener(
            NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(
            topics = "payment-events-dlt",
            groupId = "fincore-notification-dlt-replay"
    )
    public void replayPaymentEvent(
            @Payload PaymentCompletedEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        log.info(
                "Received DLT event: referenceId={}, partition={}, offset={}",
                event.getReferenceId(),
                partition,
                offset
        );

        notificationService.handlePaymentCompleted(event);

        log.info(
                "Successfully replayed DLT event: referenceId={}",
                event.getReferenceId()
        );
    }
}
