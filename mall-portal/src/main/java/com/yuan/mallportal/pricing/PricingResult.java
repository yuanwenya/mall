package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Goods subtotal only; excludes discounts, points and freight. */
public record PricingResult(List<PricedOrderLine> lines, BigDecimal goodsAmount) {
    public PricingResult {
        lines = List.copyOf(lines);
    }
}
