package com.yuan.mallauth.dto;

import java.math.BigDecimal;
import java.util.List;

/** Remote response contract only; all pricing calculations remain in portal. */
public record MemberCheckoutQuoteView(Promotion promotion, Coupon coupon, Integration integration,
                                      Amount amount, Boolean couponSelected) {
    public record Promotion(List<PromotionLine> lines, BigDecimal originalAmount,
                            BigDecimal promotionAmount, BigDecimal payableAmount) { }
    public record PromotionLine(long skuId, int quantity, BigDecimal originalUnitPrice,
                                BigDecimal originalAmount, BigDecimal promotionAmount,
                                BigDecimal payableAmount, List<Step> steps) { }
    public record Step(String type, boolean qualified, BigDecimal beforeAmount,
                       BigDecimal discountAmount, BigDecimal afterAmount) { }
    public record Coupon(List<CouponLine> lines, BigDecimal promotionPayableAmount,
                         BigDecimal couponAmount, BigDecimal payableAmount) { }
    public record CouponLine(long skuId, BigDecimal promotionPayableAmount,
                             BigDecimal couponAmount, BigDecimal payableAmount) { }
    public record Integration(long usedPoints, BigDecimal couponPayableAmount,
                              BigDecimal integrationAmount, BigDecimal payableAmount, List<Share> shares) { }
    public record Share(long skuId, BigDecimal basisAmount, BigDecimal discountAmount, BigDecimal payableAmount) { }
    public record Amount(Integration goods, BigDecimal freightAmount, BigDecimal payableAmount) { }
}
