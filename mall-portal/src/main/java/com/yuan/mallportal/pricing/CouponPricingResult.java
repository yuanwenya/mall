package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Eligible lines only; excluded lines must be retained by the later order orchestration. */
public record CouponPricingResult(BigDecimal eligibleAmount, BigDecimal discountAmount,
                                  List<DiscountShare> shares) {
    public CouponPricingResult {
        shares = List.copyOf(shares);
    }
}
