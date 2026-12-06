package payment_service.repository;

import payment_service.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // Idempotency lookup
    Optional<Payment> findByReferenceId(String referenceId);

    // Payment history for the logged-in user, newest first
    List<Payment> findByInitiatedByOrderByCreatedAtDesc(String initiatedBy);

    // Reconciliation job query
    List<Payment> findByStatusAndReconcileAttemptsLessThan(
            String status, Integer maxAttempts);
}
