package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FreightPricingServiceTest {
    private final FreightPricingService service = new FreightPricingService();

    private CouponCheckoutResult coupon(String value) {
        var amount = new BigDecimal(value);
        return new CouponCheckoutResult(List.of(new CouponCheckoutLine(101, amount, BigDecimal.ZERO, amount)),
                amount, BigDecimal.ZERO, amount);
    }

    private IntegrationPricingResult points(CouponCheckoutResult coupon, long requested) {
        return new IntegrationPricingService(new DiscountAllocator()).preview(coupon, 5000, requested);
    }

    @Test
    void oneCentBelowThresholdPaysFreightAndExactThresholdIsFree() {
        var below = coupon("98.99");
        assertEquals(new BigDecimal("6.00"), service.calculate(below, points(below, 0)).freightAmount());
        var exact = coupon("99.00");
        assertEquals(new BigDecimal("0.00"), service.calculate(exact, points(exact, 0)).freightAmount());
    }

    @Test
    void pointsDoNotRemoveFreeShippingEligibility() {
        var coupon = coupon("100.00");
        var result = service.calculate(coupon, points(coupon, 2000));
        assertEquals(new BigDecimal("0.00"), result.freightAmount());
        assertEquals(new BigDecimal("80.00"), result.payableAmount());
    }

    @Test
    void addsFreightAfterPointsWithoutDiscountingIt() {
        var coupon = coupon("90.00");
        var result = service.calculate(coupon, points(coupon, 1000));
        assertEquals(new BigDecimal("80.00"), result.goods().payableAmount());
        assertEquals(new BigDecimal("6.00"), result.freightAmount());
        assertEquals(new BigDecimal("86.00"), result.payableAmount());
    }

    @Test
    void provisionalPolicyStillChargesFreightForZeroGoodsAmount() {
        var coupon = coupon("0.00");
        assertEquals(new BigDecimal("6.00"), service.calculate(coupon, points(coupon, 0)).payableAmount());
    }

    @Test
    void rejectsMismatchedStagesOrMissingResults() {
        var coupon = coupon("90.00");
        assertThrows(IllegalArgumentException.class, () -> service.calculate(coupon, points(coupon("100.00"), 0)));
        var invalid = new IntegrationPricingResult(1000, new BigDecimal("90.00"), new BigDecimal("10.00"),
                new BigDecimal("90.00"), List.of());
        assertThrows(IllegalArgumentException.class, () -> service.calculate(coupon, invalid));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(null, points(coupon, 0)));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(coupon, null));
    }
}
