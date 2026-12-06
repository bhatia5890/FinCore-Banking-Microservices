CREATE TABLE payments (
                          id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
                          reference_id        VARCHAR(64)   NOT NULL UNIQUE,
                          from_account        VARCHAR(20)   NOT NULL,
                          to_account          VARCHAR(20)   NOT NULL,
                          amount              DECIMAL(15,2) NOT NULL,
                          status              VARCHAR(30)   NOT NULL,
                          initiated_by        VARCHAR(255)  NOT NULL,
                          failure_reason      VARCHAR(255)  NULL,
                          reconcile_attempts  INT           NOT NULL DEFAULT 0,
                          last_reconciled_at  TIMESTAMP     NULL,
                          created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          completed_at        TIMESTAMP     NULL,
                          version             BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_from_account ON payments(from_account);
CREATE INDEX idx_initiated_by ON payments(initiated_by);
CREATE INDEX idx_status ON payments(status);