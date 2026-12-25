CREATE TABLE pms_product_attribute_value (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    product_id BIGINT UNSIGNED NOT NULL,
    attribute_id BIGINT UNSIGNED NOT NULL,
    value VARCHAR(64) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_attribute (product_id, attribute_id),
    CONSTRAINT fk_attribute_value_product FOREIGN KEY (product_id)
        REFERENCES pms_product (id),
    CONSTRAINT fk_attribute_value_definition FOREIGN KEY (attribute_id)
        REFERENCES pms_product_attribute (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- 初始参数设为可选，兼容已有商品和没有parameters的旧请求。
INSERT INTO pms_product_attribute
    (id, category_id, name, type, required, input_type, sort)
VALUES
    (3, 2, '屏幕尺寸', 1, 0, 0, 30),
    (4, 2, '系统', 1, 0, 1, 40);

INSERT INTO pms_product_attribute_option (attribute_id, value, sort)
VALUES (4, 'Android', 10), (4, 'iOS', 20);
