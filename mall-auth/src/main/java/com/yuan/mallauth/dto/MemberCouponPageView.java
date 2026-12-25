package com.yuan.mallauth.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Remote display contract; listing a coupon is not authorization to use it. */
public record MemberCouponPageView(List<Item> items, Long total, Integer pageNum, Integer pageSize) {
    public record Item(long memberCouponId, long couponId, String name, String state, String scopeType,
            BigDecimal minimumAmount, BigDecimal discountAmount, int enabled,
            LocalDateTime startsAtUtc, LocalDateTime expiresAtUtc) { }
}
