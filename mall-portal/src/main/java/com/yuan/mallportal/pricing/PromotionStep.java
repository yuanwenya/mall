package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** A configured activity step, including a non-qualifying step with zero discount. */
public record PromotionStep(PromotionType type, boolean qualified,
                            BigDecimal beforeAmount, BigDecimal discountAmount,
                            BigDecimal afterAmount) {
}
