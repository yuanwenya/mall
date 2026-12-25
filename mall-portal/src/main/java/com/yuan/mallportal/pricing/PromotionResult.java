package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Line-level promotion amounts; payableAmount excludes coupons, points and freight. */
public record PromotionResult(long skuId, int quantity, BigDecimal originalUnitPrice,
                              BigDecimal originalAmount, BigDecimal promotionAmount,
                              BigDecimal payableAmount, List<PromotionStep> steps) {
    public PromotionResult {
        steps = List.copyOf(steps);
    }
}
