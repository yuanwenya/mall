ALTER TABLE sms_sku_tier_promotion
    RENAME TO sms_sku_promotion,
    MODIFY COLUMN min_quantity INT NULL,
    MODIFY COLUMN discount_rate DECIMAL(5,4) NULL,
    ADD COLUMN promotion_type VARCHAR(24) NOT NULL DEFAULT 'TIER_DISCOUNT',
    ADD COLUMN threshold_amount DECIMAL(18,2) NULL,
    ADD COLUMN reduction_amount DECIMAL(18,2) NULL,
    ADD CONSTRAINT ck_sku_promotion_shape CHECK (
        (promotion_type = 'TIER_DISCOUNT'
         AND min_quantity IS NOT NULL AND min_quantity BETWEEN 1 AND 999
         AND discount_rate IS NOT NULL AND discount_rate > 0 AND discount_rate <= 1
         AND threshold_amount IS NULL AND reduction_amount IS NULL)
        OR
        (promotion_type = 'FULL_REDUCTION'
         AND min_quantity IS NULL AND discount_rate IS NULL
         AND threshold_amount IS NOT NULL AND threshold_amount > 0
         AND reduction_amount IS NOT NULL AND reduction_amount > 0
         AND reduction_amount <= threshold_amount)
    );
