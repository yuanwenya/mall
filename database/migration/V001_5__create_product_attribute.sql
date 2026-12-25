CREATE TABLE pms_product_attribute (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    category_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(32) NOT NULL,
    type TINYINT NOT NULL COMMENT '0销售规格，1商品参数',
    required TINYINT NOT NULL DEFAULT 1 COMMENT '0可选，1必填',
    input_type TINYINT NOT NULL DEFAULT 1 COMMENT '0自由文本，1预设选项',
    sort INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attribute_category_name (category_id, name),
    CONSTRAINT fk_attribute_category FOREIGN KEY (category_id)
        REFERENCES pms_product_category (id),
    CONSTRAINT chk_attribute_type CHECK (type IN (0, 1)),
    CONSTRAINT chk_attribute_required CHECK (required IN (0, 1)),
    CONSTRAINT chk_attribute_input CHECK (input_type IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE pms_product_attribute_option (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    attribute_id BIGINT UNSIGNED NOT NULL,
    value VARCHAR(64) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attribute_option (attribute_id, value),
    CONSTRAINT fk_option_attribute FOREIGN KEY (attribute_id)
        REFERENCES pms_product_attribute (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

INSERT INTO pms_product_attribute
    (id, category_id, name, type, required, input_type, sort)
VALUES
    (1, 2, '颜色', 0, 1, 1, 10),
    (2, 2, '容量', 0, 1, 1, 20);

INSERT INTO pms_product_attribute_option (attribute_id, value, sort)
VALUES
    (1, '黑色', 10), (1, '蓝色', 20), (1, '白色', 30),
    (2, '128G', 10), (2, '256G', 20), (2, '512G', 30);
