CREATE TABLE pms_product (
                             id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                             name VARCHAR(200) NOT NULL,
                             category_id BIGINT UNSIGNED NOT NULL,
                             min_price DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
                             publish_status TINYINT NOT NULL DEFAULT 0,
                             delete_status TINYINT NOT NULL DEFAULT 0,
                             version BIGINT NOT NULL DEFAULT 0,
                             created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                             updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

                             PRIMARY KEY (id),
                             KEY idx_product_category_status
                                 (category_id, delete_status, publish_status),

                             CONSTRAINT fk_product_category
                                 FOREIGN KEY (category_id)
                                     REFERENCES pms_product_category (id),

                             CONSTRAINT chk_product_price CHECK (min_price >= 0),
                             CONSTRAINT chk_product_publish CHECK (publish_status IN (0, 1)),
                             CONSTRAINT chk_product_delete CHECK (delete_status IN (0, 1)),
                             CONSTRAINT chk_product_version CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;