ALTER TABLE ums_member_account
    ADD COLUMN frozen_points BIGINT NOT NULL DEFAULT 0 AFTER integration_points,
    ADD CONSTRAINT ck_member_frozen_points CHECK (frozen_points >= 0 AND frozen_points <= integration_points);

ALTER TABLE sms_member_coupon
    ADD COLUMN held_order_id BIGINT NULL,
    ADD KEY idx_member_coupon_held_order (held_order_id),
    ADD CONSTRAINT fk_member_coupon_held_order FOREIGN KEY (held_order_id) REFERENCES oms_order(id);

CREATE TABLE oms_order_integration_hold (
    order_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    points BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'HELD',
    created_at_utc DATETIME(3) NOT NULL,
    PRIMARY KEY (order_id),
    KEY idx_integration_hold_member (member_id, state),
    CONSTRAINT fk_integration_hold_order FOREIGN KEY (order_id) REFERENCES oms_order(id),
    CONSTRAINT fk_integration_hold_member FOREIGN KEY (member_id) REFERENCES ums_member_account(id),
    CONSTRAINT ck_integration_hold_points CHECK (points > 0 AND MOD(points, 100) = 0),
    CONSTRAINT ck_integration_hold_state CHECK (state IN ('HELD', 'USED', 'RELEASED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
