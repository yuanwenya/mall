CREATE TABLE oms_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    order_sn VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    member_coupon_id BIGINT NULL,
    used_points BIGINT NOT NULL DEFAULT 0,
    total_amount DECIMAL(18,2) NOT NULL,
    promotion_amount DECIMAL(18,2) NOT NULL,
    coupon_amount DECIMAL(18,2) NOT NULL,
    integration_amount DECIMAL(18,2) NOT NULL,
    freight_amount DECIMAL(18,2) NOT NULL,
    pay_amount DECIMAL(18,2) NOT NULL,
    receiver_name VARCHAR(64) NOT NULL,
    receiver_phone VARCHAR(32) NOT NULL,
    receiver_post_code VARCHAR(12) NOT NULL,
    receiver_province VARCHAR(64) NOT NULL,
    receiver_city VARCHAR(64) NOT NULL,
    receiver_region VARCHAR(64) NOT NULL,
    receiver_detail_address VARCHAR(255) NOT NULL,
    expire_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_sn (order_sn),
    UNIQUE KEY uk_order_request (member_id, request_key),
    KEY idx_order_timeout (status, expire_at, id),
    CONSTRAINT fk_order_member FOREIGN KEY (member_id) REFERENCES ums_member_account(id),
    CONSTRAINT ck_order_status CHECK (status IN (0,1,2,3,4,5)),
    CONSTRAINT ck_order_points CHECK (used_points >= 0),
    CONSTRAINT ck_order_amount CHECK (
        total_amount >= 0 AND promotion_amount >= 0 AND coupon_amount >= 0 AND integration_amount >= 0
        AND freight_amount >= 0 AND pay_amount >= 0
        AND total_amount - promotion_amount - coupon_amount - integration_amount + freight_amount = pay_amount
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE oms_order_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT UNSIGNED NOT NULL,
    sku_id BIGINT UNSIGNED NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    sku_code VARCHAR(64) NOT NULL,
    spec_json JSON NOT NULL,
    unit_price DECIMAL(18,2) NOT NULL,
    quantity INT NOT NULL,
    original_amount DECIMAL(18,2) NOT NULL,
    promotion_amount DECIMAL(18,2) NOT NULL,
    coupon_amount DECIMAL(18,2) NOT NULL,
    integration_amount DECIMAL(18,2) NOT NULL,
    pay_amount DECIMAL(18,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_item_sku (order_id, sku_id),
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES oms_order(id),
    CONSTRAINT ck_order_item_quantity CHECK (quantity BETWEEN 1 AND 999),
    CONSTRAINT ck_order_item_amount CHECK (
        unit_price >= 0 AND original_amount = unit_price * quantity
        AND promotion_amount >= 0 AND coupon_amount >= 0 AND integration_amount >= 0 AND pay_amount >= 0
        AND original_amount - promotion_amount - coupon_amount - integration_amount = pay_amount
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
