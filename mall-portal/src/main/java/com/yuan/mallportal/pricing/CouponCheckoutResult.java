package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** All selected lines after this coupon; excludes points and freight. */
public record CouponCheckoutResult(List<CouponCheckoutLine> lines,
                                    BigDecimal promotionPayableAmount,
                                    BigDecimal couponAmount, BigDecimal payableAmount) {
    public CouponCheckoutResult {
        lines = List.copyOf(lines);
    }
}
