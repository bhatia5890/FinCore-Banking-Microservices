package payment_service.service;

import payment_service.dto.CreatePaymentRequest;
import payment_service.entity.Payment;
import payment_service.exception.PaymentFailedException;
import payment_service.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
public class PaymentRecordService {

    private final PaymentRepository paymentRepository;

    public PaymentRecordService(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Payment saveInitiated(CreatePaymentRequest request, String userEmail) {

        Payment payment = new Payment();
        payment.setReferenceId(request.getReferenceId());
        payment.setFromAccount(request.getFromAccount());
        payment.setToAccount(request.getToAccount());
        payment.setAmount(request.getAmount());
        payment.setStatus("INITIATED");
        payment.setInitiatedBy(userEmail);
        payment.setCreatedAt(LocalDateTime.now());
        payment.setReconcileAttempts(0);

        return paymentRepository.saveAndFlush(payment);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Payment markCompleted(Long paymentId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentFailedException("Payment row missing"));

        payment.setStatus("COMPLETED");
        payment.setCompletedAt(LocalDateTime.now());

        return paymentRepository.save(payment);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markStatus(Long paymentId, String status, String reason) {

        paymentRepository.findById(paymentId).ifPresent(payment -> {
            payment.setStatus(status);
            payment.setFailureReason(
                    reason != null && reason.length() > 250
                            ? reason.substring(0, 250) : reason);
            paymentRepository.save(payment);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void incrementReconcileAttempt(Long paymentId) {

        paymentRepository.findById(paymentId).ifPresent(payment -> {
            payment.setReconcileAttempts(payment.getReconcileAttempts() + 1);
            payment.setLastReconciledAt(LocalDateTime.now());
            paymentRepository.save(payment);
        });
    }
}