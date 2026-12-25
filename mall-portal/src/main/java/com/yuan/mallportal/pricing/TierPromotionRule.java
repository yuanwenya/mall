package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A server-defined quantity threshold for one merged SKU line. */
public record TierPromotionRule(int minQuantity, BigDecimal discountRate) {
    public TierPromotionRule {
        if (minQuantity < 1 || minQuantity > 999) {
            throw new IllegalArgumentException("促销件数门槛必须在1到999之间");
        }
        if (discountRate == null || discountRate.signum() <= 0
                || discountRate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("折扣比例必须大于0且不超过1");
        }
        try {
            discountRate = discountRate.setScale(4, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("折扣比例最多支持4位有效小数", ex);
        }
    }
}
