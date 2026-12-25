package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponCheckoutTest {
    private final Instant now = Instant.parse("2026-10-30T02:00:00Z");
    private final CouponPricingService service = new CouponPricingService(new CouponScopeService(),
            new DiscountAllocator(), Clock.fixed(now, ZoneOffset.UTC));
    private final MemberCoupon claim = new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE);

    private CouponDefinition definition(CouponScope scope, String minimum) {
        return new CouponDefinition(10, scope, new CouponAmountRule(new BigDecimal(minimum), BigDecimal.TEN),
                new CouponValidity(true, now.minusSeconds(1), now.plusSeconds(1)));
    }

    private List<PromotionResult> lines() {
        var pricing = new PromotionPricingService(new PricingService());
        return List.of(pricing.calculateStacked(new SkuPriceInput(101, new BigDecimal("19.90"), 3),
                        new TierPromotionRule(3, new BigDecimal("0.9")),
                        new FullReductionRule(new BigDecimal("50"), BigDecimal.TEN)),
                pricing.calculateStacked(new SkuPriceInput(102, new BigDecimal("20"), 1), null, null));
    }

    @Test
    void preservesExcludedLineAndSubtractsCouponExactlyOnce() {
        var input = lines();
        var result = service.previewCheckout(input, claim, 8,
                definition(new CouponScope(CouponScope.Type.SKU, Set.of(101L)), "40"));
        assertEquals(List.of(101L, 102L), result.lines().stream().map(CouponCheckoutLine::skuId).toList());
        assertEquals(new BigDecimal("33.73"), result.lines().get(0).payableAmount());
        assertEquals(new BigDecimal("0.00"), result.lines().get(1).couponAmount());
        assertEquals(new BigDecimal("20.00"), result.lines().get(1).payableAmount());
        assertEquals(new BigDecimal("63.73"), result.promotionPayableAmount());
        assertEquals(new BigDecimal("10.00"), result.couponAmount());
        assertEquals(new BigDecimal("53.73"), result.payableAmount());
        assertEquals(new BigDecimal("43.73"), input.get(0).payableAmount());
        assertThrows(UnsupportedOperationException.class, () -> result.lines().clear());
    }

    @Test
    void allScopeRetainsAllocationRemainderAndTotalConservation() {
        var result = service.previewCheckout(lines(), claim, 8,
                definition(new CouponScope(CouponScope.Type.ALL, Set.of()), "60"));
        assertEquals(new BigDecimal("6.86"), result.lines().get(0).couponAmount());
        assertEquals(new BigDecimal("3.14"), result.lines().get(1).couponAmount());
        assertEquals(result.promotionPayableAmount(), result.couponAmount().add(result.payableAmount()));
    }

    @Test
    void failedCouponDoesNotSilentlyReturnAnOrdinaryCheckout() {
        assertThrows(IllegalArgumentException.class, () -> service.previewCheckout(lines(), claim, 8,
                definition(new CouponScope(CouponScope.Type.SKU, Set.of(101L)), "50")));
    }
}
