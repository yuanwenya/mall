CREATE TABLE export_admission (
    id INT PRIMARY KEY
) ENGINE=InnoDB;
INSERT INTO export_admission VALUES (1);

CREATE TABLE export_job (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    filter_json JSON NOT NULL,
    trace_id CHAR(32) CHARACTER SET ascii NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'NEW',
    attempts INT NOT NULL DEFAULT 0,
    token CHAR(36) CHARACTER SET ascii NULL,
    upper_id BIGINT NOT NULL,
    last_id BIGINT NOT NULL DEFAULT 0,
    rows_written BIGINT NOT NULL DEFAULT 0,
    cancel_requested TINYINT NOT NULL DEFAULT 0,
    available_at DATETIME(3) NOT NULL,
    deadline_at DATETIME(3) NULL,
    lease_until DATETIME(3) NULL,
    expires_at DATETIME(3) NOT NULL,
    file_name VARCHAR(100) CHARACTER SET ascii NULL,
    file_size BIGINT NULL,
    sha256 CHAR(64) CHARACTER SET ascii NULL,
    error_code VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    KEY idx_export_due(state,available_at,id),
    KEY idx_export_owner(owner_id,state,expires_at),
    CONSTRAINT ck_export_state CHECK(state IN ('NEW','RUNNING','SUCCESS','FAILED','CANCELLED','EXPIRED')),
    CONSTRAINT ck_export_counts CHECK(owner_id>0 AND attempts>=0 AND rows_written>=0 AND last_id>=0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
