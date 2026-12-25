package com.yuan.mallportal.pricing;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberCouponTest {
    @Test
    void acceptsOnlyTheOwnerWithAnAvailableClaim() {
        var coupon = new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE);
        assertDoesNotThrow(() -> coupon.requireOwnedAndAvailable(8));
        assertThrows(IllegalArgumentException.class, () -> coupon.requireOwnedAndAvailable(9));
        assertThrows(IllegalArgumentException.class, () -> coupon.requireOwnedAndAvailable(0));
    }

    @Test
    void rejectsHeldAndUsedWithoutChangingState() {
        for (var state : new MemberCoupon.State[]{MemberCoupon.State.HELD, MemberCoupon.State.USED}) {
            var coupon = new MemberCoupon(501, 8, 10, state);
            assertThrows(IllegalArgumentException.class, () -> coupon.requireOwnedAndAvailable(8));
            assertEquals(state, coupon.state());
        }
    }

    @Test
    void rejectsInvalidRecords() {
        assertThrows(IllegalArgumentException.class, () -> new MemberCoupon(0, 8, 10, MemberCoupon.State.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> new MemberCoupon(501, 0, 10, MemberCoupon.State.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> new MemberCoupon(501, 8, 0, MemberCoupon.State.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> new MemberCoupon(501, 8, 10, null));
    }

    @Test
    void pricingRejectsWrongOwnerBeforeAccessingRules() {
        var service = new CouponPricingService(new CouponScopeService(), new DiscountAllocator(), Clock.systemUTC());
        var error = assertThrows(IllegalArgumentException.class, () -> service.preview(null,
                new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE), 9, null));
        assertEquals("不能使用其他会员的券", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> service.preview(null, null, 8, null));
    }
}
