-- Run manually in mall_rebuild after V006. Choose a sellable SKU.
-- Use the tier SKU to learn stacking, or another SKU for a single full reduction.
-- This script never overwrites an existing activity of either type.
SET @learning_full_sku_id = 102;
INSERT INTO sms_sku_promotion
    (sku_id, name, enabled, starts_at, ends_at, promotion_type,
     min_quantity, discount_rate, threshold_amount, reduction_amount)
SELECT s.id, 'Learning: spend 100, save 10 once', 1,
       CURRENT_TIMESTAMP(3) - INTERVAL 1 DAY,
       CURRENT_TIMESTAMP(3) + INTERVAL 7 DAY, 'FULL_REDUCTION',
       NULL, NULL, 100.00, 10.00
FROM pms_sku_stock s
JOIN pms_product p ON p.id = s.product_id
WHERE s.id = @learning_full_sku_id
  AND s.status = 1 AND p.publish_status = 1 AND p.delete_status = 0
  AND s.stock - s.lock_stock > 0
  AND NOT EXISTS (SELECT 1 FROM sms_sku_promotion t
                  WHERE t.sku_id = s.id AND t.promotion_type = 'FULL_REDUCTION');

SELECT id, sku_id, promotion_type, min_quantity, discount_rate,
       threshold_amount, reduction_amount, enabled, starts_at, ends_at
FROM sms_sku_promotion WHERE sku_id = @learning_full_sku_id;
