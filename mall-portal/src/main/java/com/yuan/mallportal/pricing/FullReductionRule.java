package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A single reduction for one eligible SKU line, not a repeating threshold. */
public record FullReductionRule(BigDecimal thresholdAmount, BigDecimal reductionAmount) {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    public FullReductionRule {
        thresholdAmount = amount(thresholdAmount);
        reductionAmount = amount(reductionAmount);
        if (reductionAmount.compareTo(thresholdAmount) > 0) {
            throw new IllegalArgumentException("满减金额不能超过门槛金额");
        }
    }

    private static BigDecimal amount(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("满减门槛和减免必须为金额范围内的正数");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("满减门槛和减免必须能精确到分", ex);
        }
    }
}
