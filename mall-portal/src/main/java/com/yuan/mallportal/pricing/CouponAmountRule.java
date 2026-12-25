package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Fixed-amount coupon rule loaded by the server; does not represent coupon ownership. */
public record CouponAmountRule(BigDecimal minimumAmount, BigDecimal discountAmount) {
    private static final BigDecimal MAX = new BigDecimal("9999999999999999.99");

    public CouponAmountRule {
        minimumAmount = amount(minimumAmount);
        discountAmount = amount(discountAmount);
        if (discountAmount.signum() == 0) {
            throw new IllegalArgumentException("券优惠金额必须大于0");
        }
    }

    private static BigDecimal amount(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("券金额必须非负且不超过金额上限");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("券金额必须能精确到分", ex);
        }
    }
}
