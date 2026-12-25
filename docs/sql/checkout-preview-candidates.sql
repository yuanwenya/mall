-- Run against the learning mall_rebuild database. Read-only candidate lookup.
SELECT s.id AS sku_id, p.name, s.price,
       s.stock - s.lock_stock AS available_stock
FROM pms_sku_stock s
JOIN pms_product p ON p.id = s.product_id
WHERE s.status = 1
  AND p.publish_status = 1
  AND p.delete_status = 0
  AND s.stock > s.lock_stock
ORDER BY s.id
LIMIT 10;
