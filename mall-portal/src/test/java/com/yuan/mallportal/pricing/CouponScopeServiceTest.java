package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponScopeServiceTest {
    private final CouponScopeService service = new CouponScopeService();

    private List<PromotionResult> lines() {
        var pricing = new PromotionPricingService(new PricingService());
        return List.of(pricing.calculateStacked(new SkuPriceInput(101, new BigDecimal("19.90"), 3),
                        new TierPromotionRule(3, new BigDecimal("0.9")),
                        new FullReductionRule(new BigDecimal("50"), BigDecimal.TEN)),
                pricing.calculateStacked(new SkuPriceInput(102, new BigDecimal("20"), 1), null, null));
    }

    @Test
    void skuScopeUsesOnlyEligiblePostPromotionAmounts() {
        var bases = service.selectEligible(lines(), new CouponScope(CouponScope.Type.SKU, Set.of(101L)));
        assertEquals(List.of(new DiscountBase(101, new BigDecimal("43.73"))), bases);
        var allocated = new DiscountAllocator().allocate(bases, BigDecimal.TEN);
        assertEquals(new BigDecimal("10.00"), allocated.get(0).discountAmount());
        assertEquals(new BigDecimal("33.73"), allocated.get(0).payableAmount());
    }

    @Test
    void explicitAllIncludesBothLinesAndUnmatchedSkuMeansNoCandidates() {
        assertEquals(2, service.selectEligible(lines(), new CouponScope(CouponScope.Type.ALL, Set.of())).size());
        assertTrue(service.selectEligible(lines(), new CouponScope(CouponScope.Type.SKU, Set.of(999L))).isEmpty());
    }

    @Test
    void emptySkuScopeCannotAccidentallyBecomeAllScope() {
        assertThrows(IllegalArgumentException.class, () -> new CouponScope(CouponScope.Type.SKU, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new CouponScope(CouponScope.Type.ALL, Set.of(101L)));
        assertThrows(IllegalArgumentException.class, () -> new CouponScope(null, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new CouponScope(CouponScope.Type.SKU, Set.of(-1L)));
    }

    @Test
    void rejectsDuplicateLinesAndProtectsScopeAndResults() {
        var ids = new HashSet<>(Set.of(101L));
        var scope = new CouponScope(CouponScope.Type.SKU, ids);
        ids.clear();
        var bases = service.selectEligible(lines(), scope);
        assertEquals(1, bases.size());
        assertThrows(UnsupportedOperationException.class, bases::clear);
        assertThrows(IllegalArgumentException.class, () -> service.selectEligible(
                List.of(lines().get(0), lines().get(0)), scope));
        assertThrows(IllegalArgumentException.class, () -> service.selectEligible(List.of(), scope));
    }
}
