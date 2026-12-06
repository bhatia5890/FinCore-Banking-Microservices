
package account_service.controller;

import account_service.dto.AccountResponse;
import account_service.dto.CreateAccountRequest;
import account_service.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import account_service.dto.InternalTransferRequest;
import org.springframework.core.env.Environment;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;
    private final Environment environment;

    public AccountController(AccountService accountService, Environment environment) {
        this.accountService = accountService;
        this.environment = environment;
    }

    // Public health check
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        String port = environment.getProperty("local.server.port");
        return ResponseEntity.ok("Account Service is running on port: " + port);
    }

    // Create a new account
    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody CreateAccountRequest request) {

        String email = getCurrentUserEmail();

        AccountResponse response =
                accountService.createAccount(request, email);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Retrieve all accounts belonging to the logged-in user
    @GetMapping
    public ResponseEntity<List<AccountResponse>> getMyAccounts() {

        String email = getCurrentUserEmail();

        return ResponseEntity.ok(accountService.getMyAccounts(email));
    }



    // Retrieve a specific account
    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccount(
            @PathVariable String accountNumber) {

        String email = getCurrentUserEmail();

        return ResponseEntity.ok(
                accountService.getAccount(accountNumber, email)
        );
    }

    // Retrieve account balance
    @GetMapping("/{accountNumber}/balance")
    public ResponseEntity<Map<String, Object>> getBalance(
            @PathVariable String accountNumber) {

        String email = getCurrentUserEmail();

        BigDecimal balance =
                accountService.getBalance(accountNumber, email);

        return ResponseEntity.ok(Map.of(
                "accountNumber", accountNumber,
                "balance", balance
        ));
    }

    // Extract authenticated user's email from SecurityContextHolder
    private String getCurrentUserEmail() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication.getName() == null) {
            throw new IllegalStateException("No authenticated user found");
        }

        return authentication.getName();
    }

    @PostMapping("/internal/transfer")
    public ResponseEntity<Map<String, String>> internalTransfer(
            @Valid @RequestBody InternalTransferRequest request) {

        String email = getCurrentUserEmail();

        accountService.transfer(
                request.getFromAccount(),
                request.getToAccount(),
                request.getAmount(),
                email
        );

        return ResponseEntity.ok(Map.of("status", "TRANSFER_COMPLETED"));
    }
}
