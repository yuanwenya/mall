package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponDefinitionTest {
    private final Instant now = Instant.parse("2026-10-30T02:00:00Z");
    private final CouponScope scope = new CouponScope(CouponScope.Type.ALL, Set.of());
    private final CouponAmountRule rule = new CouponAmountRule(BigDecimal.TEN, BigDecimal.ONE);
    private final CouponValidity validity = new CouponValidity(true, now.minusSeconds(1), now.plusSeconds(1));
    private final MemberCoupon claim = new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE);
    private final CouponPricingService service = new CouponPricingService(
            new CouponScopeService(), new DiscountAllocator(), Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void rejectsDifferentTemplateBeforeReadingLines() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> service.preview(null, claim, 8, new CouponDefinition(11, scope, rule, validity)));
        assertEquals("领取记录与券模板不匹配", error.getMessage());
    }

    @Test
    void matchingTemplateUsesItsBundledRules() {
        var line = new PromotionPricingService(new PricingService()).calculateStacked(
                new SkuPriceInput(101, new BigDecimal("10.00"), 1), null, null);
        var result = service.preview(List.of(line), claim, 8, new CouponDefinition(10, scope, rule, validity));
        assertEquals(new BigDecimal("9.00"), result.shares().get(0).payableAmount());
    }

    @Test
    void requiresCompleteTemplate() {
        assertThrows(IllegalArgumentException.class, () -> new CouponDefinition(0, scope, rule, validity));
        assertThrows(IllegalArgumentException.class, () -> new CouponDefinition(10, null, rule, validity));
        assertThrows(IllegalArgumentException.class, () -> new CouponDefinition(10, scope, null, validity));
        assertThrows(IllegalArgumentException.class, () -> new CouponDefinition(10, scope, rule, null));
    }
}
