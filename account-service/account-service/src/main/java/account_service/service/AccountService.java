
package account_service.service;

import account_service.dto.AccountResponse;
import account_service.dto.CreateAccountRequest;
import account_service.entity.Account;
import account_service.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import account_service.exception.InsufficientBalanceException;
import account_service.exception.InvalidTransferException;
import java.math.BigDecimal;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    // Create a new bank account
    @Transactional
    public AccountResponse createAccount(
            CreateAccountRequest request, String ownerEmail) {

        Account account = new Account();

        account.setAccountNumber(generateAccountNumber());
        account.setOwnerEmail(ownerEmail);
        account.setAccountType(request.getAccountType());
        account.setBalance(BigDecimal.ZERO);
        account.setStatus("ACTIVE");
        account.setCreatedAt(LocalDateTime.now());

        Account saved = accountRepository.save(account);

        return toResponse(saved);
    }

    // Retrieve all accounts belonging to a user
    @Transactional(readOnly = true)
    public List<AccountResponse> getMyAccounts(String ownerEmail) {

        return accountRepository.findByOwnerEmail(ownerEmail)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // Retrieve one account and verify ownership
    @Transactional(readOnly = true)
    public AccountResponse getAccount(
            String accountNumber, String ownerEmail) {

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Account not found: " + accountNumber));

        // Users can only access their own accounts
        if (!account.getOwnerEmail().equals(ownerEmail)) {
            throw new IllegalArgumentException(
                    "Account not found: " + accountNumber);
        }

        return toResponse(account);
    }

    // Retrieve account balance
    @Transactional(readOnly = true)
    public BigDecimal getBalance(
            String accountNumber, String ownerEmail) {

        return getAccount(accountNumber, ownerEmail).getBalance();
    }

    // Generate a unique account number
    private String generateAccountNumber() {

        String number;

        do {
            number = "ACC" + System.currentTimeMillis()
                    + (int) (Math.random() * 1000);

        } while (accountRepository.existsByAccountNumber(number));

        return number;
    }

    // Convert Account entity into AccountResponse DTO
    private AccountResponse toResponse(Account account) {

        AccountResponse response = new AccountResponse();

        response.setId(account.getId());
        response.setAccountNumber(account.getAccountNumber());
        response.setOwnerEmail(account.getOwnerEmail());
        response.setAccountType(account.getAccountType());
        response.setBalance(account.getBalance());
        response.setStatus(account.getStatus());
        response.setCreatedAt(account.getCreatedAt());

        return response;
    }

    @Transactional
    public void transfer(String fromAccountNumber,
                         String toAccountNumber,
                         BigDecimal amount,
                         String requesterEmail) {

        // Malformed request -> 400
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new InvalidTransferException("Cannot transfer to the same account");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransferException("Amount must be greater than zero");
        }

        // Not found -> 404
        Account from = accountRepository.findByAccountNumber(fromAccountNumber)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Source account not found: " + fromAccountNumber));

        Account to = accountRepository.findByAccountNumber(toAccountNumber)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Destination account not found: " + toAccountNumber));

        // Ownership: same message as not-found, deliberately
        if (!from.getOwnerEmail().equals(requesterEmail)) {
            throw new IllegalArgumentException(
                    "Source account not found: " + fromAccountNumber);
        }

        if (!"ACTIVE".equals(from.getStatus()) || !"ACTIVE".equals(to.getStatus())) {
            throw new InvalidTransferException("Both accounts must be ACTIVE");
        }

        // Cannot be fulfilled -> 422
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in " + fromAccountNumber);
        }

        // The money movement: both sides, one transaction
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));

        accountRepository.save(from);
        accountRepository.save(to);
    }
}
