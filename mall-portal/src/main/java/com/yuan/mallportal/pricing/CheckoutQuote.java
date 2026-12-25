package com.yuan.mallportal.pricing;

/** All calculation stages with or without one coupon; not a persisted order. */
public record CheckoutQuote(PromotionPreviewResult promotion,
                                   CouponCheckoutResult coupon,
                                   IntegrationPricingResult integration,
                                   CheckoutAmountResult amount, boolean couponSelected) {
}
