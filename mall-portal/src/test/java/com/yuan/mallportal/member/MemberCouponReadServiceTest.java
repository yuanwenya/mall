package com.yuan.mallportal.member;

import com.yuan.mallportal.member.mapper.MemberCouponMapper;
import com.yuan.mallportal.member.model.CouponTemplateRow;
import com.yuan.mallportal.member.service.MemberCouponReadService;
import com.yuan.mallportal.pricing.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberCouponReadServiceTest {
    private static class Store implements MemberCouponMapper {
        MemberCoupon claimed = new MemberCoupon(501, 8, 10, MemberCoupon.State.AVAILABLE);
        CouponTemplateRow row = template("SKU", 1);
        List<Long> skus = List.of(101L);
        int templateReads;
        public MemberCoupon selectOwnedCoupon(long id, long memberId) {
            return claimed != null && claimed.id() == id && claimed.memberId() == memberId ? claimed : null;
        }
        public CouponTemplateRow selectTemplate(long id) { templateReads++; return row; }
        public List<Long> selectSkuIds(long id) { return skus; }
    }

    private static CouponTemplateRow template(String type, int enabled) {
        return new CouponTemplateRow(10, type, new BigDecimal("50.00"), BigDecimal.TEN, enabled,
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));
    }

    @Test
    void loadsClaimTemplateAndSkuScopeUsingExplicitUtc() {
        var loaded = new MemberCouponReadService(new Store()).loadOwnedAvailable(501, 8);
        assertEquals(501, loaded.memberCoupon().id());
        assertEquals(10, loaded.definition().id());
        assertEquals(java.util.Set.of(101L), loaded.definition().scope().skuIds());
        assertEquals(Instant.parse("2026-11-01T00:00:00Z"), loaded.definition().validity().startsAt());
    }

    @Test
    void someoneElsesCouponAndMissingCouponStopBeforeTemplateRead() {
        var store = new Store(); var reader = new MemberCouponReadService(store);
        assertThrows(IllegalArgumentException.class, () -> reader.loadOwnedAvailable(501, 9));
        assertThrows(IllegalArgumentException.class, () -> reader.loadOwnedAvailable(999, 8));
        assertEquals(0, store.templateReads);
    }

    @Test
    void heldOrUsedCouponCannotBeReadForPricing() {
        for (var state : List.of(MemberCoupon.State.HELD, MemberCoupon.State.USED)) {
            var store = new Store(); store.claimed = new MemberCoupon(501, 8, 10, state);
            assertThrows(IllegalArgumentException.class,
                    () -> new MemberCouponReadService(store).loadOwnedAvailable(501, 8));
            assertEquals(0, store.templateReads);
        }
    }

    @Test
    void allScopeRequiresAnEmptySkuListRatherThanSilentlyIgnoringRows() {
        var store = new Store(); store.row = template("ALL", 1); store.skus = List.of();
        assertEquals(CouponScope.Type.ALL,
                new MemberCouponReadService(store).loadOwnedAvailable(501, 8).definition().scope().type());
        store.skus = List.of(101L);
        assertThrows(IllegalStateException.class, () -> new MemberCouponReadService(store).loadOwnedAvailable(501, 8));
    }

    @Test
    void invalidDatabaseScopeAndAmountsAreServerErrors() {
        var store = new Store(); store.skus = List.of();
        assertThrows(IllegalStateException.class, () -> new MemberCouponReadService(store).loadOwnedAvailable(501, 8));
        store.skus = List.of(101L, 101L);
        assertThrows(IllegalStateException.class, () -> new MemberCouponReadService(store).loadOwnedAvailable(501, 8));
        store.skus = List.of(101L); store.row = new CouponTemplateRow(10, "SKU", BigDecimal.ZERO,
                BigDecimal.ZERO, 1, template("SKU", 1).startsAtUtc(), template("SKU", 1).expiresAtUtc());
        assertThrows(IllegalStateException.class, () -> new MemberCouponReadService(store).loadOwnedAvailable(501, 8));
    }

    @Test
    void readDoesNotTreatDisabledTemplateAsUsableOrReserveCoupon() {
        var store = new Store(); store.row = template("SKU", 0);
        var loaded = new MemberCouponReadService(store).loadOwnedAvailable(501, 8);
        assertFalse(loaded.definition().validity().enabled());
        assertThrows(IllegalArgumentException.class,
                () -> loaded.definition().validity().requireUsable(Instant.parse("2026-11-02T00:00:00Z")));
        assertEquals(MemberCoupon.State.AVAILABLE, store.claimed.state());
    }
}
