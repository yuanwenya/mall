CREATE TABLE inbox_event (
 consumer_name VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 event_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 payload_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 payload JSON NOT NULL,
 state VARCHAR(16) NOT NULL DEFAULT 'RECEIVED',
 attempts INT NOT NULL DEFAULT 0,
 last_error VARCHAR(200) NULL,
 updated_at DATETIME(3) NOT NULL,
 PRIMARY KEY(consumer_name,event_id),
 CONSTRAINT ck_inbox_state CHECK(state IN ('RECEIVED','DONE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE inbox_failure (
 failure_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
 consumer_name VARCHAR(64) NOT NULL,
 raw_body MEDIUMBLOB NOT NULL,
 state VARCHAR(16) NOT NULL,
 attempts INT NOT NULL DEFAULT 0,
 next_attempt_at DATETIME(3) NOT NULL,
 lease_until DATETIME(3) NULL,
 claim_token VARCHAR(64) NULL,
 last_error VARCHAR(200) NOT NULL,
 updated_at DATETIME(3) NOT NULL,
 KEY idx_inbox_retry(state,next_attempt_at,failure_key),
 CONSTRAINT ck_inbox_failure_state CHECK(state IN ('RETRY','PROCESSING','DONE','DEAD')),
 CONSTRAINT ck_inbox_failure_attempts CHECK(attempts>=0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- R08 originally delayed dispatch itself. The Rabbit TTL now supplies the delay.
-- Preserve event IDs and previously attempted or completed evidence.
UPDATE outbox_event SET next_attempt_at=created_at
 WHERE producer='mall-portal' AND event_type='ORDER_TIMEOUT'
 AND state='NEW' AND attempts=0;

