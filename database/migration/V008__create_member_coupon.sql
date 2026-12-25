CREATE TABLE sms_coupon_template (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(128) NOT NULL,
    scope_type VARCHAR(8) NOT NULL,
    minimum_amount DECIMAL(18, 2) NOT NULL,
    discount_amount DECIMAL(18, 2) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    starts_at_utc DATETIME(6) NOT NULL,
    expires_at_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_coupon_scope CHECK (scope_type IN ('ALL', 'SKU')),
    CONSTRAINT ck_coupon_minimum CHECK (minimum_amount >= 0),
    CONSTRAINT ck_coupon_discount CHECK (discount_amount > 0),
    CONSTRAINT ck_coupon_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT ck_coupon_period CHECK (starts_at_utc < expires_at_utc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sms_member_coupon (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    coupon_id BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE',
    PRIMARY KEY (id),
    KEY idx_member_coupon_state (member_id, state),
    CONSTRAINT fk_member_coupon_member FOREIGN KEY (member_id) REFERENCES ums_member_account (id),
    CONSTRAINT fk_member_coupon_template FOREIGN KEY (coupon_id) REFERENCES sms_coupon_template (id),
    CONSTRAINT ck_member_coupon_state CHECK (state IN ('AVAILABLE', 'HELD', 'USED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sms_coupon_sku (
    coupon_id BIGINT NOT NULL,
    sku_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (coupon_id, sku_id),
    CONSTRAINT fk_coupon_sku_template FOREIGN KEY (coupon_id) REFERENCES sms_coupon_template (id),
    CONSTRAINT fk_coupon_sku_stock FOREIGN KEY (sku_id) REFERENCES pms_sku_stock (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
