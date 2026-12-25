-- The leading sku_id column of the new index also supports the existing FK.
ALTER TABLE sms_sku_promotion
    ADD UNIQUE KEY uk_sku_promotion_type (sku_id, promotion_type),
    DROP INDEX uk_tier_promotion_sku;
