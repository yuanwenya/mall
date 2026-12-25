package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponPricingServiceTest {
    private final CouponPricingService service = new CouponPricingService(
            new CouponScopeService(), new DiscountAllocator(),
            Clock.fixed(Instant.parse("2026-10-30T02:00:00Z"), ZoneOffset.UTC));
    private final CouponScope scope = new CouponScope(CouponScope.Type.SKU, Set.of(101L));

    private CouponPricingResult preview(List<PromotionResult> lines, CouponScope scope,
                                         CouponAmountRule rule) {
        return service.preview(lines, new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 8,
                new CouponDefinition(10, scope, rule, new CouponValidity(true,
                        Instant.parse("2026-10-30T00:00:00Z"), Instant.parse("2026-10-31T00:00:00Z"))));
    }

    private List<PromotionResult> lines(String price) {
        var pricing = new PromotionPricingService(new PricingService());
        return List.of(pricing.calculateStacked(new SkuPriceInput(101, new BigDecimal(price), 1), null, null),
                pricing.calculateStacked(new SkuPriceInput(102, new BigDecimal("100"), 1), null, null));
    }

    private CouponAmountRule rule(String minimum, String discount) {
        return new CouponAmountRule(new BigDecimal(minimum), new BigDecimal(discount));
    }

    @Test
    void excludedAmountsCannotCompleteThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> preview(lines("43.73"), scope, rule("50", "10")));
    }

    @Test
    void thresholdIsInclusiveAndOneCentBelowFails() {
        assertThrows(IllegalArgumentException.class,
                () -> preview(lines("49.99"), scope, rule("50", "10")));
        var result = preview(lines("50.00"), scope, rule("50", "10"));
        assertEquals(new BigDecimal("50.00"), result.eligibleAmount());
        assertEquals(new BigDecimal("40.00"), result.shares().get(0).payableAmount());
        assertEquals(1, result.shares().size());
    }

    @Test
    void usesPostPromotionAmountRatherThanOriginalAmount() {
        var pricing = new PromotionPricingService(new PricingService());
        var line = pricing.calculateTier(new SkuPriceInput(101, new BigDecimal("100"), 1),
                new TierPromotionRule(1, new BigDecimal("0.9")));
        assertThrows(IllegalArgumentException.class,
                () -> preview(List.of(line), scope, rule("100", "10")));
        assertEquals(new BigDecimal("90.00"), preview(List.of(line), scope,
                rule("90", "10")).eligibleAmount());
    }

    @Test
    void rejectsNoMatchingLinesAndDiscountExceedingEligibleAmount() {
        var unmatched = new CouponScope(CouponScope.Type.SKU, Set.of(999L));
        assertThrows(IllegalArgumentException.class,
                () -> preview(lines("10"), unmatched, rule("0", "1")));
        assertThrows(IllegalArgumentException.class,
                () -> preview(lines("10"), scope, rule("0", "11")));
        var free = preview(lines("10"), scope, rule("0", "10"));
        assertEquals(new BigDecimal("0.00"), free.shares().get(0).payableAmount());
    }

    @Test
    void allScopeAllocatesExactlyOnceAndProtectsResults() {
        var all = new CouponScope(CouponScope.Type.ALL, Set.of());
        var result = preview(lines("100"), all, rule("200", "10"));
        assertEquals(new BigDecimal("10.00"), result.shares().stream()
                .map(DiscountShare::discountAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertThrows(UnsupportedOperationException.class, () -> result.shares().clear());
    }

    @Test
    void validatesFixedCouponAmountsAndRequiredRule() {
        assertThrows(IllegalArgumentException.class, () -> rule("-1", "1"));
        assertThrows(IllegalArgumentException.class, () -> rule("1", "0"));
        assertThrows(IllegalArgumentException.class, () -> rule("1.001", "1"));
        assertThrows(IllegalArgumentException.class, () -> rule("1", "0.001"));
        assertThrows(IllegalArgumentException.class, () -> preview(lines("10"), scope, null));
        assertEquals(new BigDecimal("0.00"), rule("0", "1").minimumAmount());
    }
}
