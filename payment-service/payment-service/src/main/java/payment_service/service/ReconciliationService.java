package payment_service.service;

import payment_service.entity.Payment;
import payment_service.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ReconciliationService {

    private static final Logger log =
            LoggerFactory.getLogger(ReconciliationService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentRecordService paymentRecordService;

    @Value("${reconciliation.max.attempts}")
    private Integer maxAttempts;

    public ReconciliationService(PaymentRepository paymentRepository,
                                 PaymentRecordService paymentRecordService) {
        this.paymentRepository = paymentRepository;
        this.paymentRecordService = paymentRecordService;
    }

    @Scheduled(fixedDelayString = "${reconciliation.interval.ms}")
    public void reconcilePending() {

        List<Payment> pending = paymentRepository
                .findByStatusAndReconcileAttemptsLessThan(
                        "PENDING_RECONCILIATION", maxAttempts);

        if (pending.isEmpty()) {
            return;
        }

        log.info("Reconciling {} pending payment(s)", pending.size());

        for (Payment payment : pending) {

            // A full implementation queries Account Service for a ledger
            // entry matching this referenceId:
            //   found   -> markCompleted
            //   absent and the settlement window has passed -> FAILED
            // That requires a ledger table in Account Service keyed by
            // referenceId, which is the natural next step for this project.

            log.warn("Payment {} needs reconciliation (attempt {} of {})",
                    payment.getReferenceId(),
                    payment.getReconcileAttempts() + 1,
                    maxAttempts);

            paymentRecordService.incrementReconcileAttempt(payment.getId());

            if (payment.getReconcileAttempts() + 1 >= maxAttempts) {
                log.error("Payment {} exhausted reconciliation attempts. "
                                + "Manual intervention required.",
                        payment.getReferenceId());
            }
        }
    }
}