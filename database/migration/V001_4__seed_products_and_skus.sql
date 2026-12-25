INSERT INTO pms_product (id, name, category_id)
VALUES (1, '学习手机A', 2), (2, '学习手机B', 2);

INSERT INTO pms_sku_stock
(id, product_id, sku_code, spec_json, price, stock, lock_stock, status)
VALUES
    (101, 1, 'LEARN-A-BLACK-128',
     JSON_OBJECT('颜色', '黑色', '容量', '128G'), 699.00, 20, 0, 1),
    (102, 1, 'LEARN-A-BLUE-256',
     JSON_OBJECT('颜色', '蓝色', '容量', '256G'), 899.00, 10, 0, 1),
    (201, 2, 'LEARN-B-BLACK-128',
     JSON_OBJECT('颜色', '黑色', '容量', '128G'), 1299.00, 15, 0, 1);

UPDATE pms_product p
    JOIN (
    SELECT product_id, MIN(price) AS min_price
    FROM pms_sku_stock
    WHERE status = 1
    GROUP BY product_id
    ) s ON s.product_id = p.id
    SET p.min_price = s.min_price,
        p.publish_status = 1,
        p.version = p.version + 1
WHERE p.id IN (1, 2);