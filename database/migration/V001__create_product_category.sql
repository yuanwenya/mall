CREATE TABLE pms_product_category (
                                      id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                                      parent_id BIGINT UNSIGNED NOT NULL DEFAULT 0,
                                      name VARCHAR(64) NOT NULL,
                                      sort INT NOT NULL DEFAULT 0,
                                      created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                                      updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
                                      PRIMARY KEY (id),
                                      KEY idx_category_parent_sort (parent_id, sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;