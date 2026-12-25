-- Run manually in mall_rebuild only after Flyway V006 has succeeded.
-- Replace 101 with one chosen sellable SKU. Does not overwrite an existing rule.
SET @learning_sku_id = 201;
INSERT INTO sms_sku_promotion
    (sku_id, name, enabled, starts_at, ends_at, min_quantity, discount_rate)
SELECT s.id, 'Learning: three units, 10 percent off', 1,
       CURRENT_TIMESTAMP(3) - INTERVAL 1 DAY,
       CURRENT_TIMESTAMP(3) + INTERVAL 7 DAY, 3, 0.9000
FROM pms_sku_stock s
JOIN pms_product p ON p.id = s.product_id
WHERE s.id = @learning_sku_id
  AND s.status = 1 AND p.publish_status = 1 AND p.delete_status = 0
  AND s.stock - s.lock_stock >= 3
  AND NOT EXISTS (SELECT 1 FROM sms_sku_promotion t
                  WHERE t.sku_id = s.id AND t.promotion_type = 'TIER_DISCOUNT');

SELECT id, sku_id, name, enabled, starts_at, ends_at, min_quantity, discount_rate
FROM sms_sku_promotion WHERE sku_id = @learning_sku_id;
