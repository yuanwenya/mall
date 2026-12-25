package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

public record PromotionPreviewResult(List<PromotionResult> lines, BigDecimal originalAmount,
                                     BigDecimal promotionAmount, BigDecimal payableAmount) {
    public PromotionPreviewResult {
        lines = List.copyOf(lines);
    }
}
