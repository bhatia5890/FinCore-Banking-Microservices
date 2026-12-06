package payment_service.controller;

import payment_service.dto.CreatePaymentRequest;
import payment_service.dto.PaymentResponse;
import payment_service.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Payment Service is running!");
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody CreatePaymentRequest request,
            HttpServletRequest httpRequest) {

        String email = getCurrentUserEmail();
        String token = extractToken(httpRequest);

        PaymentResponse response =
                paymentService.createPayment(request, email, token);

        // 200 for a duplicate, 201 for a newly created payment
        HttpStatus status = response.isDuplicate()
                ? HttpStatus.OK
                : HttpStatus.CREATED;

        return ResponseEntity.status(status).body(response);
    }

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getMyPayments() {
        return ResponseEntity.ok(
                paymentService.getMyPayments(getCurrentUserEmail()));
    }

    @GetMapping("/{referenceId}")
    public ResponseEntity<PaymentResponse> getPayment(
            @PathVariable String referenceId) {

        return ResponseEntity.ok(
                paymentService.getByReferenceId(referenceId, getCurrentUserEmail()));
    }

    private String getCurrentUserEmail() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication.getName() == null) {
            throw new IllegalStateException("No authenticated user found");
        }

        return authentication.getName();
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            throw new IllegalStateException("Missing bearer token");
        }

        return header.substring(7);
    }
}