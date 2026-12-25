package com.yuan.mallportal.pricing;

import java.util.List;
import java.math.BigDecimal;

/** Internal orchestration; member/coupon/balance must come from a future trusted read layer. */
public class CheckoutQuoteFacade {
    private final CheckoutService checkoutService;
    private final CouponPricingService couponService;
    private final IntegrationPricingService integrationService;
    private final FreightPricingService freightService;

    public CheckoutQuoteFacade(CheckoutService checkoutService, CouponPricingService couponService,
                                 IntegrationPricingService integrationService, FreightPricingService freightService) {
        this.checkoutService = checkoutService;
        this.couponService = couponService;
        this.integrationService = integrationService;
        this.freightService = freightService;
    }

    public CheckoutQuote quoteWithCoupon(List<SkuSelection> selections, MemberCoupon memberCoupon,
                                                long currentMemberId, CouponDefinition definition,
                                                long availablePoints, long requestedPoints) {
        requireMember(currentMemberId);
        var promotion = checkoutService.previewPromotions(selections);
        var coupon = couponService.previewCheckout(promotion.lines(), memberCoupon, currentMemberId, definition);
        return finishQuote(promotion, coupon, availablePoints, requestedPoints, true);
    }

    public CheckoutQuote quoteWithoutCoupon(List<SkuSelection> selections, long currentMemberId,
                                             long availablePoints, long requestedPoints) {
        requireMember(currentMemberId);
        var promotion = checkoutService.previewPromotions(selections);
        var lines = promotion.lines().stream().map(line -> new CouponCheckoutLine(line.skuId(),
                line.payableAmount(), new BigDecimal("0.00"), line.payableAmount())).toList();
        var coupon = new CouponCheckoutResult(lines, promotion.payableAmount(),
                new BigDecimal("0.00"), promotion.payableAmount());
        return finishQuote(promotion, coupon, availablePoints, requestedPoints, false);
    }

    private CheckoutQuote finishQuote(PromotionPreviewResult promotion, CouponCheckoutResult coupon,
                                       long availablePoints, long requestedPoints, boolean couponSelected) {
        var integration = integrationService.preview(coupon, availablePoints, requestedPoints);
        var amount = freightService.calculate(coupon, integration);
        return new CheckoutQuote(promotion, coupon, integration, amount, couponSelected);
    }

    private void requireMember(long currentMemberId) {
        if (currentMemberId <= 0) {
            throw new IllegalArgumentException("当前会员身份无效");
        }
    }
}
