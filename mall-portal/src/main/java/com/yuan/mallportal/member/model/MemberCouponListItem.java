package com.yuan.mallportal.member.model;

import com.yuan.mallportal.pricing.MemberCoupon;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Display snapshot, not a guarantee that the coupon applies to the selected goods. */
public record MemberCouponListItem(long memberCouponId, long couponId, String name,
        MemberCoupon.State state, String scopeType, BigDecimal minimumAmount, BigDecimal discountAmount,
        int enabled, LocalDateTime startsAtUtc, LocalDateTime expiresAtUtc) { }
