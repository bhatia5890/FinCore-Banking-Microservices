package payment_service.client;

import payment_service.exception.AccountNotFoundException;
import payment_service.exception.InsufficientBalanceException;
import payment_service.exception.InvalidTransferException;
import payment_service.exception.PaymentFailedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import java.math.BigDecimal;
import java.util.Map;

@Component
public class AccountServiceClient {

    private final RestClient accountRestClient;

    public AccountServiceClient(RestClient accountRestClient) {
        this.accountRestClient = accountRestClient;
    }

    @CircuitBreaker(name = "accountService", fallbackMethod = "transferFallback")
    public void transfer(String fromAccount,
                         String toAccount,
                         BigDecimal amount,
                         String bearerToken) {

        try {
            accountRestClient.post()
                    .uri("/accounts/internal/transfer")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "fromAccount", fromAccount,
                            "toAccount", toAccount,
                            "amount", amount
                    ))
                    .retrieve()
                    // 422 - valid request, cannot be fulfilled
                    .onStatus(
                            status -> status.value() == 422,
                            (req, res) -> {
                                throw new InsufficientBalanceException(
                                        "Insufficient balance in " + fromAccount);
                            }
                    )
                    // 400 - malformed request
                    .onStatus(
                            status -> status.value() == 400,
                            (req, res) -> {
                                throw new InvalidTransferException(
                                        "Invalid transfer request");
                            }
                    )
                    // 404 - account not found or not owned
                    .onStatus(
                            status -> status.value() == 404,
                            (req, res) -> {
                                throw new AccountNotFoundException(
                                        "Account not found");
                            }
                    )
                    // 409 - optimistic lock conflict, retryable
                    .onStatus(
                            status -> status.value() == 409,
                            (req, res) -> {
                                throw new PaymentFailedException(
                                        "Concurrent modification. Retry.");
                            }
                    )
                    // Any other 5xx - unknown outcome
                    .onStatus(
                            status -> status.is5xxServerError(),
                            (req, res) -> {
                                throw new PaymentFailedException(
                                        "Account Service error: " + res.getStatusCode());
                            }
                    )
                    .toBodilessEntity();

        } catch (ResourceAccessException exception) {
            // Timeout or connection refused - we do NOT know what happened
            throw new PaymentFailedException(
                    "Account Service unreachable: " + exception.getMessage());
        }
    }
    /**
     * Invoked when Account Service fails or the circuit is OPEN.
     * The outcome is unknown, so PaymentService records PENDING_RECONCILIATION.
     */
    private void transferFallback(String fromAccount,
                                  String toAccount,
                                  BigDecimal amount,
                                  String bearerToken,
                                  Throwable cause) {
        throw new PaymentFailedException(
                "Account Service is temporarily unavailable; transfer outcome is unknown. "
                        + "Reason: " + cause.getClass().getSimpleName());
    }

}
