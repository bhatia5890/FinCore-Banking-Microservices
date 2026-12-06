
package account_service.repository;

import account_service.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    // Find all accounts belonging to a particular user
    List<Account> findByOwnerEmail(String ownerEmail);

    // Find an account using its account number
    Optional<Account> findByAccountNumber(String accountNumber);

    // Check whether an account number already exists
    boolean existsByAccountNumber(String accountNumber);
}
