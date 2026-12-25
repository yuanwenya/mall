package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Goods after points, excluding freight; balances are not modified. */
public record IntegrationPricingResult(long usedPoints, BigDecimal couponPayableAmount,
                                       BigDecimal integrationAmount, BigDecimal payableAmount,
                                       List<DiscountShare> shares) {
    public IntegrationPricingResult {
        shares = List.copyOf(shares);
    }
}
