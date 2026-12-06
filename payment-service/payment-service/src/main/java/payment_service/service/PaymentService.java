package payment_service.service;

import payment_service.client.AccountServiceClient;
import payment_service.dto.CreatePaymentRequest;
import payment_service.dto.PaymentResponse;
import payment_service.entity.Payment;
import payment_service.exception.AccountNotFoundException;
import payment_service.exception.InsufficientBalanceException;
import payment_service.exception.InvalidTransferException;
import payment_service.exception.PaymentFailedException;
import payment_service.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PaymentService {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final AccountServiceClient accountServiceClient;
    private final PaymentRecordService paymentRecordService;

    public PaymentService(PaymentRepository paymentRepository,
                          AccountServiceClient accountServiceClient,
                          PaymentRecordService paymentRecordService) {
        this.paymentRepository = paymentRepository;
        this.accountServiceClient = accountServiceClient;
        this.paymentRecordService = paymentRecordService;
    }

    public PaymentResponse createPayment(CreatePaymentRequest request,
                                         String userEmail,
                                         String bearerToken) {

        // ---- IDEMPOTENCY LAYER 1: fast path ----
        Optional<Payment> existing =
                paymentRepository.findByReferenceId(request.getReferenceId());

        if (existing.isPresent()) {
            log.info("Duplicate payment for referenceId={}",
                    request.getReferenceId());
            PaymentResponse response = toResponse(existing.get());
            response.setDuplicate(true);
            return response;
        }

        // ---- RECORD INTENT (own transaction, commits immediately) ----
        Payment payment;
        try {
            payment = paymentRecordService.saveInitiated(request, userEmail);
        } catch (DataIntegrityViolationException exception) {
            // ---- IDEMPOTENCY LAYER 2: the real guarantee ----
            // Two concurrent requests both passed layer 1. One won the
            // INSERT, the other hit the UNIQUE constraint. The DATABASE,
            // not our code, prevented the duplicate.
            log.warn("Concurrent duplicate blocked by UNIQUE constraint: {}",
                    request.getReferenceId());

            Payment original = paymentRepository
                    .findByReferenceId(request.getReferenceId())
                    .orElseThrow(() -> new PaymentFailedException(
                            "Payment conflict could not be resolved"));

            PaymentResponse response = toResponse(original);
            response.setDuplicate(true);
            return response;
        }

        // ---- EXECUTE (deliberately outside any transaction of ours) ----
        try {
            accountServiceClient.transfer(
                    request.getFromAccount(),
                    request.getToAccount(),
                    request.getAmount(),
                    bearerToken
            );

            return toResponse(paymentRecordService.markCompleted(payment.getId()));

        } catch (InsufficientBalanceException | InvalidTransferException
                 | AccountNotFoundException exception) {
            // Downstream EXPLICITLY rejected us. Nothing happened.
            // Safe to record as FAILED.
            log.warn("Payment rejected for referenceId={}: {}",
                    request.getReferenceId(), exception.getMessage());
            paymentRecordService.markStatus(
                    payment.getId(), "FAILED", exception.getMessage());
            throw exception;

        } catch (PaymentFailedException exception) {
            // Timeout, connection refused or 5xx.
            // We do NOT know whether the transfer happened.
            log.error("UNKNOWN outcome for referenceId={}: {}",
                    request.getReferenceId(), exception.getMessage());
            paymentRecordService.markStatus(
                    payment.getId(),
                    "PENDING_RECONCILIATION",
                    exception.getMessage());
            throw new PaymentFailedException(
                    "Payment status is being confirmed. Reference: "
                            + request.getReferenceId());
        }
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(String userEmail) {
        return paymentRepository
                .findByInitiatedByOrderByCreatedAtDesc(userEmail)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaymentResponse getByReferenceId(String referenceId, String userEmail) {

        Payment payment = paymentRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + referenceId));

        if (!payment.getInitiatedBy().equals(userEmail)) {
            throw new IllegalArgumentException("Payment not found: " + referenceId);
        }

        return toResponse(payment);
    }

    private PaymentResponse toResponse(Payment payment) {
        PaymentResponse response = new PaymentResponse();
        response.setId(payment.getId());
        response.setReferenceId(payment.getReferenceId());
        response.setFromAccount(payment.getFromAccount());
        response.setToAccount(payment.getToAccount());
        response.setAmount(payment.getAmount());
        response.setStatus(payment.getStatus());
        response.setFailureReason(payment.getFailureReason());
        response.setCreatedAt(payment.getCreatedAt());
        response.setCompletedAt(payment.getCompletedAt());
        response.setDuplicate(false);
        return response;
    }
}