CREATE TABLE oms_cart_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    sku_id BIGINT UNSIGNED NOT NULL,
    quantity INT NOT NULL,
    checked TINYINT NOT NULL DEFAULT 1,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_member_sku (member_id, sku_id),
    CONSTRAINT fk_cart_member FOREIGN KEY (member_id) REFERENCES ums_member_account (id),
    CONSTRAINT fk_cart_sku FOREIGN KEY (sku_id) REFERENCES pms_sku_stock (id),
    CONSTRAINT ck_cart_quantity CHECK (quantity BETWEEN 1 AND 999),
    CONSTRAINT ck_cart_checked CHECK (checked IN (0, 1)),
    CONSTRAINT ck_cart_version CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
