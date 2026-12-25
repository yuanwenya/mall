package com.yuan.mallportal.pricing;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponValidityTest {
    private final Instant start = Instant.parse("2026-10-30T02:00:00Z");
    private final Instant end = start.plusSeconds(3600);

    @Test
    void includesStartAndExcludesEnd() {
        var rule = new CouponValidity(true, start, end);
        assertThrows(IllegalArgumentException.class, () -> rule.requireUsable(start.minusNanos(1)));
        assertDoesNotThrow(() -> rule.requireUsable(start));
        assertDoesNotThrow(() -> rule.requireUsable(end.minusNanos(1)));
        assertThrows(IllegalArgumentException.class, () -> rule.requireUsable(end));
        assertThrows(IllegalArgumentException.class, () -> rule.requireUsable(end.plusSeconds(1)));
    }

    @Test
    void rejectsDisabledMissingAndReversedWindows() {
        assertThrows(IllegalArgumentException.class, () -> new CouponValidity(false, start, end).requireUsable(start));
        assertThrows(IllegalArgumentException.class, () -> new CouponValidity(true, null, end));
        assertThrows(IllegalArgumentException.class, () -> new CouponValidity(true, end, start));
        assertThrows(IllegalArgumentException.class, () -> new CouponValidity(true, start, start));
        assertThrows(IllegalArgumentException.class, () -> new CouponValidity(true, start, end).requireUsable(null));
    }

    @Test
    void pricingRejectsExpiryBeforeScopeOrAmountCalculation() {
        var service = new CouponPricingService(new CouponScopeService(), new DiscountAllocator(),
                Clock.fixed(end, ZoneOffset.UTC));
        var error = assertThrows(IllegalArgumentException.class,
                () -> service.preview(null, new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 8,
                        new CouponDefinition(10, new CouponScope(CouponScope.Type.ALL, java.util.Set.of()),
                                new CouponAmountRule(java.math.BigDecimal.ZERO, java.math.BigDecimal.ONE),
                                new CouponValidity(true, start, end))));
        assertEquals("券已过期", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> service.preview(null,
                new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 8, null));
    }
}
