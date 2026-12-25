package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntegrationPricingServiceTest {
    private final IntegrationPricingService service = new IntegrationPricingService(new DiscountAllocator());

    private CouponCheckoutResult coupon(String first, String second) {
        var a = new BigDecimal(first);
        var b = new BigDecimal(second);
        return new CouponCheckoutResult(List.of(
                new CouponCheckoutLine(101, a, BigDecimal.ZERO, a),
                new CouponCheckoutLine(102, b, BigDecimal.ZERO, b)), a.add(b), BigDecimal.ZERO, a.add(b));
    }

    @Test
    void usesConfirmedRateAndAllocatesAfterCoupon() {
        var result = service.preview(coupon("33.73", "20.00"), 5000, 1000);
        assertEquals(1000, result.usedPoints());
        assertEquals(new BigDecimal("53.73"), result.couponPayableAmount());
        assertEquals(new BigDecimal("10.00"), result.integrationAmount());
        assertEquals(new BigDecimal("43.73"), result.payableAmount());
        assertEquals(new BigDecimal("10.00"), result.shares().stream()
                .map(DiscountShare::discountAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertThrows(UnsupportedOperationException.class, () -> result.shares().clear());
    }

    @Test
    void acceptsExactCapAndRejectsExcessWithoutClipping() {
        assertEquals(new BigDecimal("80.00"), service.preview(coupon("60.00", "40.00"), 5000, 2000).payableAmount());
        assertThrows(IllegalArgumentException.class, () -> service.preview(coupon("60.00", "40.00"), 5000, 2100));
        assertThrows(IllegalArgumentException.class, () -> service.preview(coupon("33.73", "20.00"), 5000, 1100));
    }

    @Test
    void neverRoundsTheCapUpToPermitExtraPoints() {
        assertThrows(IllegalArgumentException.class, () -> service.preview(coupon("4.99", "0.00"), 100, 100));
        assertEquals(new BigDecimal("4.00"), service.preview(coupon("5.00", "0.00"), 100, 100).payableAmount());
    }

    @Test
    void validatesMinimumStepAndBalance() {
        var input = coupon("100.00", "0.00");
        for (long points : new long[]{-1, 1, 99, 101, 150}) {
            assertThrows(IllegalArgumentException.class, () -> service.preview(input, 5000, points));
        }
        assertThrows(IllegalArgumentException.class, () -> service.preview(input, 999, 1000));
        assertThrows(IllegalArgumentException.class, () -> service.preview(input, -1, 0));
    }

    @Test
    void zeroMeansDoNotUsePointsAndDoesNotRequireMinimum() {
        var result = service.preview(coupon("0.00", "0.00"), 0, 0);
        assertEquals(0, result.usedPoints());
        assertEquals(new BigDecimal("0.00"), result.payableAmount());
        assertThrows(IllegalArgumentException.class, () -> service.preview(coupon("0.00", "0.00"), 100, 100));
    }

    @Test
    void rejectsWrongInputTotalAndPreservesOriginalCouponResult() {
        var input = coupon("33.73", "20.00");
        service.preview(input, 5000, 1000);
        assertEquals(new BigDecimal("53.73"), input.payableAmount());
        var wrong = new CouponCheckoutResult(input.lines(), input.promotionPayableAmount(),
                input.couponAmount(), new BigDecimal("100.00"));
        assertThrows(IllegalArgumentException.class, () -> service.preview(wrong, 5000, 1000));
        assertThrows(IllegalArgumentException.class, () -> service.preview(null, 0, 0));
    }
}
