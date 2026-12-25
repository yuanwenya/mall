CREATE TABLE pms_sku_stock (
                               id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                               product_id BIGINT UNSIGNED NOT NULL,
                               sku_code VARCHAR(64) NOT NULL,
                               spec_json JSON NOT NULL,
                               price DECIMAL(18, 2) NOT NULL,
                               stock INT NOT NULL DEFAULT 0,
                               lock_stock INT NOT NULL DEFAULT 0,
                               status TINYINT NOT NULL DEFAULT 1,
                               version BIGINT NOT NULL DEFAULT 0,
                               created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                               updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
                               PRIMARY KEY (id),
                               UNIQUE KEY uk_sku_code (sku_code),
                               KEY idx_sku_product_status (product_id, status),
                               CONSTRAINT fk_sku_product FOREIGN KEY (product_id)
                                   REFERENCES pms_product (id),
                               CONSTRAINT chk_sku_price CHECK (price >= 0),
                               CONSTRAINT chk_sku_stock CHECK (
                                   stock >= 0 AND lock_stock >= 0 AND lock_stock <= stock
                                   ),
                               CONSTRAINT chk_sku_status CHECK (status IN (0, 1)),
                               CONSTRAINT chk_sku_version CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;