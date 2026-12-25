package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutQuoteFacadeTest {
    private final Instant now = Instant.parse("2026-10-30T02:00:00Z");

    private CheckoutQuoteFacade facade() {
        var pricing = new PricingService();
        var checkout = new CheckoutService(new CheckoutItemNormalizer(),
                ids -> ids.stream().map(id -> new SkuQuote(id,
                        new BigDecimal(id == 101 ? "19.90" : "20.00"), 100)).toList(), pricing,
                ids -> List.of(new SkuPromotion(1, 101, PromotionType.TIER_DISCOUNT, 3,
                                new BigDecimal("0.9"), null, null),
                        new SkuPromotion(2, 101, PromotionType.FULL_REDUCTION, null, null,
                                new BigDecimal("50.00"), BigDecimal.TEN)),
                new PromotionPricingService(pricing));
        var allocator = new DiscountAllocator();
        return new CheckoutQuoteFacade(checkout,
                new CouponPricingService(new CouponScopeService(), allocator, Clock.fixed(now, ZoneOffset.UTC)),
                new IntegrationPricingService(allocator), new FreightPricingService());
    }

    private CouponDefinition definition(String minimum) {
        return new CouponDefinition(10, new CouponScope(CouponScope.Type.SKU, Set.of(101L)),
                new CouponAmountRule(new BigDecimal(minimum), BigDecimal.TEN),
                new CouponValidity(true, now.minusSeconds(1), now.plusSeconds(1)));
    }

    @Test
    void orchestratesEveryStageAndPreservesAllStageResults() {
        var result = facade().quoteWithCoupon(List.of(new SkuSelection(101, 1), new SkuSelection(101, 2),
                        new SkuSelection(102, 1)),
                new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 8, definition("40"), 5000, 1000);
        assertEquals(new BigDecimal("79.70"), result.promotion().originalAmount());
        assertEquals(new BigDecimal("63.73"), result.promotion().payableAmount());
        assertEquals(new BigDecimal("53.73"), result.coupon().payableAmount());
        assertEquals(new BigDecimal("43.73"), result.integration().payableAmount());
        assertEquals(new BigDecimal("6.00"), result.amount().freightAmount());
        assertEquals(new BigDecimal("49.73"), result.amount().payableAmount());
        assertSame(result.integration(), result.amount().goods());
        assertTrue(result.couponSelected());
    }

    @Test
    void doesNotReturnAPartialQuoteWhenCouponThresholdFails() {
        assertThrows(IllegalArgumentException.class, () -> facade().quoteWithCoupon(
                List.of(new SkuSelection(101, 3), new SkuSelection(102, 1)),
                new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 8, definition("50"), 5000, 1000));
    }

    @Test
    void noCouponPreservesPromotionAmountsAndStillAllowsPoints() {
        var result = facade().quoteWithoutCoupon(List.of(new SkuSelection(101, 3), new SkuSelection(102, 1)),
                8, 5000, 1000);
        assertFalse(result.couponSelected());
        assertEquals(new BigDecimal("0.00"), result.coupon().couponAmount());
        assertEquals(result.promotion().payableAmount(), result.coupon().payableAmount());
        assertEquals(new BigDecimal("53.73"), result.integration().payableAmount());
        assertEquals(new BigDecimal("59.73"), result.amount().payableAmount());
    }

    @Test
    void noCouponAndZeroPointsRetainGoodsPriceAndAddFreight() {
        var result = facade().quoteWithoutCoupon(List.of(new SkuSelection(101, 3), new SkuSelection(102, 1)),
                8, 0, 0);
        assertEquals(new BigDecimal("63.73"), result.integration().payableAmount());
        assertEquals(new BigDecimal("69.73"), result.amount().payableAmount());
    }

    @Test
    void bothBranchesRejectAnInvalidMemberIdentifier() {
        assertThrows(IllegalArgumentException.class, () -> facade().quoteWithoutCoupon(null, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> facade().quoteWithCoupon(null, null, 0, null, 0, 0));
    }
}
