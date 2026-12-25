CREATE TABLE sms_sku_tier_promotion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sku_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(100) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 0,
    starts_at DATETIME(3) NOT NULL,
    ends_at DATETIME(3) NOT NULL,
    min_quantity INT NOT NULL,
    discount_rate DECIMAL(5,4) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tier_promotion_sku (sku_id),
    CONSTRAINT fk_tier_promotion_sku FOREIGN KEY (sku_id) REFERENCES pms_sku_stock(id),
    CONSTRAINT ck_tier_promotion_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT ck_tier_promotion_time CHECK (ends_at > starts_at),
    CONSTRAINT ck_tier_promotion_quantity CHECK (min_quantity BETWEEN 1 AND 999),
    CONSTRAINT ck_tier_promotion_rate CHECK (discount_rate > 0 AND discount_rate <= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
