package com.yuan.mallportal.pricing;

import java.time.Instant;

/** Template enabled state and half-open validity window; not member ownership/use state. */
public record CouponValidity(boolean enabled, Instant startsAt, Instant expiresAt) {
    public CouponValidity {
        if (startsAt == null || expiresAt == null || !startsAt.isBefore(expiresAt)) {
            throw new IllegalArgumentException("券有效期起止时间无效");
        }
    }

    public void requireUsable(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("校验时间不能为空");
        }
        if (!enabled) {
            throw new IllegalArgumentException("券已停用");
        }
        if (now.isBefore(startsAt)) {
            throw new IllegalArgumentException("券尚未到使用时间");
        }
        if (!now.isBefore(expiresAt)) {
            throw new IllegalArgumentException("券已过期");
        }
    }
}
