-- Keep deleted history while allowing one active row per member and SKU.
ALTER TABLE oms_cart_item
    ADD COLUMN delete_status TINYINT NOT NULL DEFAULT 0,
    ADD COLUMN active_sku_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN delete_status = 0 THEN sku_id ELSE NULL END
    ) STORED,
    ADD CONSTRAINT ck_cart_delete_status CHECK (delete_status IN (0, 1)),
    ADD UNIQUE KEY uk_cart_active_member_sku (member_id, active_sku_id),
    ADD KEY idx_cart_member_active (member_id, delete_status, id),
    DROP INDEX uk_cart_member_sku;
