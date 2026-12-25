package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** One database activity; only fields belonging to its type may be populated. */
public record SkuPromotion(long promotionId, long skuId, PromotionType promotionType,
                           Integer minQuantity, BigDecimal discountRate,
                           BigDecimal thresholdAmount, BigDecimal reductionAmount) {
}
