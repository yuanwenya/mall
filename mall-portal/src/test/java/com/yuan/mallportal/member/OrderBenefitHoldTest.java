package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.OrderPlacementConflictException;
import com.yuan.mallportal.member.mapper.OrderBenefitMapper;
import com.yuan.mallportal.member.service.OrderBenefitHoldService;
import java.time.LocalDateTime;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;

import static org.junit.jupiter.api.Assertions.*;

/** Transaction participation and SQL mapping only; memory fixture, no JDBC/Redis or application startup. */
class OrderBenefitHoldTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 0, 0);
    private static class Tx implements SmartTransactionObject {
        boolean active, rollback;
        public boolean isRollbackOnly() { return rollback; }
        public void flush() { }
    }
    private static class Fixture implements OrderBenefitMapper {
        final Tx state = new Tx();
        boolean couponHeld;
        Long heldOrder;
        long total = 1000, frozen = 200;
        Long ledgerPoints;
        boolean rejectCoupon, rejectFreeze, rejectLedger;
        Integer forcedCount;
        final List<String> calls = new ArrayList<>();
        int commits, rollbacks;
        final AbstractPlatformTransactionManager manager;
        final OrderBenefitHoldService service;
        Fixture() {
            manager = new AbstractPlatformTransactionManager() {
                boolean oldCouponHeld;
                Long oldOrder, oldLedger;
                long oldFrozen;
                protected Object doGetTransaction() { return state; }
                protected boolean isExistingTransaction(Object tx) { return state.active; }
                protected void doBegin(Object tx, TransactionDefinition definition) {
                    state.active = true; state.rollback = false;
                    oldCouponHeld = couponHeld; oldOrder = heldOrder; oldFrozen = frozen; oldLedger = ledgerPoints;
                }
                protected void doCommit(DefaultTransactionStatus status) { commits++; }
                protected void doRollback(DefaultTransactionStatus status) {
                    couponHeld = oldCouponHeld; heldOrder = oldOrder; frozen = oldFrozen; ledgerPoints = oldLedger; rollbacks++;
                }
                protected void doSetRollbackOnly(DefaultTransactionStatus status) { state.rollback = true; }
                protected void doCleanupAfterCompletion(Object tx) { state.active = false; state.rollback = false; }
            };
            var advice = new TransactionInterceptor(); advice.setTransactionManager(manager);
            advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource()); advice.afterPropertiesSet();
            var proxy = new ProxyFactory(new OrderBenefitHoldService(this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(advice); service = (OrderBenefitHoldService) proxy.getProxy();
        }
        void order(Runnable action) { new TransactionTemplate(manager).executeWithoutResult(status -> action.run()); }
        public int holdCoupon(long member, long auth, long order, long coupon, LocalDateTime now) {
            assertTrue(state.active); assertEquals(8, member); assertEquals(2, auth); assertEquals(42, order);
            assertEquals(12, coupon); assertEquals(NOW, now); calls.add("coupon");
            if (forcedCount != null) return forcedCount;
            if (rejectCoupon || couponHeld) return 0;
            couponHeld = true; heldOrder = order; return 1;
        }
        public int freezePoints(long member, long auth, long order, long points) {
            assertTrue(state.active); assertEquals(8, member); assertEquals(2, auth); assertEquals(42, order); calls.add("freeze");
            if (rejectFreeze || total - frozen < points) return 0;
            frozen += points; return 1;
        }
        public int insertPointsHold(long member, long order, long points, LocalDateTime now) {
            assertTrue(state.active); assertEquals(8, member); assertEquals(42, order); assertEquals(NOW, now); calls.add("ledger");
            if (rejectLedger) return 0;
            ledgerPoints = points; return 1;
        }
    }
    @Test void mandatoryAndWritableTransactionAreRequired() {
        var f = new Fixture();
        assertThrows(IllegalTransactionStateException.class, () -> f.service.hold(8, 2, 42, 12L, 100, NOW));
        var tx = new TransactionTemplate(f.manager); tx.setReadOnly(true);
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> f.service.hold(8, 2, 42, 12L, 100, NOW)));
        assertTrue(f.calls.isEmpty()); assertEquals(0, f.commits);
    }
    @Test void holdsCouponThenFreezesPointsAndWritesOwnedOrderLedger() {
        var f = new Fixture();
        f.order(() -> {
            f.service.hold(8, 2, 42, 12L, 100, NOW);
            assertEquals(0, f.commits); assertTrue(f.state.active);
        });
        assertEquals(List.of("coupon", "freeze", "ledger"), f.calls);
        assertTrue(f.couponHeld); assertEquals(42L, f.heldOrder); assertEquals(300, f.frozen);
        assertEquals(100L, f.ledgerPoints); assertEquals(1, f.commits);
        var none = new Fixture(); none.order(() -> none.service.hold(8, 2, 42, null, 0, NOW));
        assertTrue(none.calls.isEmpty());
    }
    @Test void pointsFailureRollsBackPreviouslyHeldCoupon() {
        var f = new Fixture(); f.rejectFreeze = true;
        assertThrows(OrderPlacementConflictException.class, () -> f.order(() -> f.service.hold(8, 2, 42, 12L, 100, NOW)));
        assertFalse(f.couponHeld); assertNull(f.heldOrder); assertEquals(200, f.frozen); assertNull(f.ledgerPoints);
        assertEquals(1, f.rollbacks); assertEquals(0, f.commits);
        var shortPoints = new Fixture();
        assertThrows(OrderPlacementConflictException.class,
                () -> shortPoints.order(() -> shortPoints.service.hold(8, 2, 42, null, 900, NOW)));
    }
    @Test void ledgerFailureOrLaterOrderFailureRestoresBothResources() {
        var f = new Fixture(); f.rejectLedger = true;
        assertThrows(OrderPlacementConflictException.class, () -> f.order(() -> f.service.hold(8, 2, 42, 12L, 100, NOW)));
        assertFalse(f.couponHeld); assertEquals(200, f.frozen); assertNull(f.ledgerPoints);
        var later = new Fixture();
        assertThrows(IllegalStateException.class, () -> later.order(() -> {
            later.service.hold(8, 2, 42, 12L, 100, NOW); throw new IllegalStateException("simulated outbox failure");
        }));
        assertFalse(later.couponHeld); assertEquals(200, later.frozen); assertNull(later.ledgerPoints);
    }
    @Test void invalidInputsAndUnavailableCouponDoNotProceedAndBadRowsFail() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.order(() -> f.service.hold(8, 2, 42, 12L, 50, NOW)));
        assertTrue(f.calls.isEmpty());
        f.rejectCoupon = true;
        assertThrows(OrderPlacementConflictException.class, () -> f.order(() -> f.service.hold(8, 2, 42, 12L, 100, NOW)));
        assertEquals(List.of("coupon"), f.calls); assertEquals(200, f.frozen);
        var bad = new Fixture(); bad.forcedCount = 2;
        assertThrows(IllegalStateException.class, () -> bad.order(() -> bad.service.hold(8, 2, 42, 12L, 0, NOW)));
    }
    @Test void sqlBindsOrderOwnershipPeriodAccountVersionAndAvailablePoints() throws Exception {
        var config = new Configuration();
        for (String resource : List.of("mapper/OrderBenefitMapper.xml", "mapper/MemberAccountMapper.xml")) {
            try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertNotNull(input); new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        var args = Map.of("memberId", 8L, "authVersion", 2L, "orderId", 42L, "memberCouponId", 12L, "points", 100L, "nowUtc", NOW);
        String prefix = "com.yuan.mallportal.member.mapper.OrderBenefitMapper.";
        String coupon = config.getMappedStatement(prefix + "holdCoupon").getBoundSql(args).getSql();
        assertTrue(coupon.contains("mc.state = 'AVAILABLE' AND mc.held_order_id IS NULL"));
        assertTrue(coupon.contains("o.member_id = mc.member_id")); assertTrue(coupon.contains("o.member_coupon_id = mc.id"));
        assertTrue(coupon.contains("ct.starts_at_utc <= ? AND ct.expires_at_utc > ?"));
        assertTrue(coupon.contains("m.auth_version = ?"));
        String points = config.getMappedStatement(prefix + "freezePoints").getBoundSql(args).getSql();
        assertTrue(points.contains("m.integration_points - m.frozen_points >= ?"));
        assertTrue(points.contains("o.used_points = ?"));
        String ledger = config.getMappedStatement(prefix + "insertPointsHold").getBoundSql(args).getSql();
        assertTrue(ledger.contains("o.member_id = ?")); assertTrue(ledger.contains("'HELD'"));
        String account = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberAccountMapper.selectAccountById")
                .getBoundSql(Map.of("id", 8L)).getSql();
        assertTrue(account.contains("integration_points - frozen_points AS integration_points"));
    }
}
