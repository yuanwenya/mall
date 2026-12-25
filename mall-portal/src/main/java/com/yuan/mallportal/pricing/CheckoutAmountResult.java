package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** Goods pricing plus learning freight; no order, payment or delivery authorization. */
public record CheckoutAmountResult(IntegrationPricingResult goods,
                                    BigDecimal freightAmount, BigDecimal payableAmount) {
}
