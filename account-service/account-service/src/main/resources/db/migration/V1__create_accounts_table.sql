
CREATE TABLE accounts (
                          id BIGINT AUTO_INCREMENT PRIMARY KEY,
                          account_number VARCHAR(20) NOT NULL UNIQUE,
                          owner_email VARCHAR(255) NOT NULL,
                          account_type VARCHAR(20) NOT NULL,
                          balance DECIMAL(15,2) NOT NULL DEFAULT 0.00,
                          status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                          created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_owner_email ON accounts(owner_email);
