CREATE TABLE notifications (
                               id              BIGINT AUTO_INCREMENT PRIMARY KEY,
                               event_id        VARCHAR(64)   NOT NULL UNIQUE,
                               reference_id    VARCHAR(64)   NOT NULL,
                               recipient       VARCHAR(255)  NOT NULL,
                               channel         VARCHAR(20)   NOT NULL,
                               subject         VARCHAR(255)  NOT NULL,
                               body            TEXT          NOT NULL,
                               status          VARCHAR(20)   NOT NULL,
                               failure_reason  VARCHAR(255)  NULL,
                               created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               sent_at         TIMESTAMP     NULL,
                               version         BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_recipient ON notifications(recipient);
CREATE INDEX idx_reference_id ON notifications(reference_id);