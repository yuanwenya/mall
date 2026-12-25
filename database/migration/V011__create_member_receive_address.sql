CREATE TABLE ums_member_receive_address (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    phone_number VARCHAR(32) NOT NULL,
    default_status TINYINT NOT NULL DEFAULT 0,
    post_code VARCHAR(12) NOT NULL DEFAULT '',
    province VARCHAR(64) NOT NULL,
    city VARCHAR(64) NOT NULL,
    region VARCHAR(64) NOT NULL,
    detail_address VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_receive_address_member (member_id, default_status, id),
    CONSTRAINT fk_receive_address_member FOREIGN KEY (member_id) REFERENCES ums_member_account(id),
    CONSTRAINT ck_receive_address_default CHECK (default_status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
