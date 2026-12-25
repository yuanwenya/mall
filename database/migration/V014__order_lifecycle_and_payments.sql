ALTER TABLE oms_order
 ADD COLUMN pay_time DATETIME(3) NULL,
 ADD COLUMN cancel_time DATETIME(3) NULL,
 ADD COLUMN provider_payment_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL;
CREATE TABLE payment_notification (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 event_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 payment_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 order_id BIGINT NOT NULL,
 fingerprint CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 fact_payload JSON NOT NULL,
 outcome VARCHAR(32) NOT NULL,
 received_at_utc DATETIME(3) NOT NULL,
 UNIQUE KEY uk_payment_event(event_id),
 UNIQUE KEY uk_payment_transaction(payment_id),
 KEY idx_payment_order(order_id),
 CONSTRAINT fk_payment_order FOREIGN KEY(order_id) REFERENCES oms_order(id),
 CONSTRAINT ck_payment_outcome CHECK(outcome IN ('PAID','REFUND_PENDING'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE payment_refund_task (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 payment_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 amount DECIMAL(18,2) NOT NULL,
 state VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 attempts INT NOT NULL DEFAULT 0,
 next_attempt_at DATETIME(3) NOT NULL,
 lease_until DATETIME(3) NULL,
 claim_token VARCHAR(64) NULL,
 last_error VARCHAR(200) NULL,
 UNIQUE KEY uk_refund_payment(payment_id),
 KEY idx_refund_due(state,next_attempt_at,id),
 CONSTRAINT fk_refund_order FOREIGN KEY(order_id) REFERENCES oms_order(id),
 CONSTRAINT ck_refund_amount CHECK(amount>=0),
 CONSTRAINT ck_refund_attempts CHECK(attempts>=0),
 CONSTRAINT ck_refund_state CHECK(state IN ('PENDING','PROCESSING','RETRY','DONE','DEAD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
