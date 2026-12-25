package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.OrderStockUnavailableException;
import com.yuan.mallportal.member.service.OrderStockReservationService;
import com.yuan.mallportal.pricing.CheckoutItemNormalizer;
import com.yuan.mallportal.pricing.SkuSelection;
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

/** Real Spring propagation/proxy checks with a snapshot-restoring memory manager. No JDBC/Redis/server. */
class OrderStockReservationTest {
    private record Stock(int total, int locked, long version, boolean sellable) { }
    private static class Tx implements SmartTransactionObject {
        boolean active, rollback;
        public boolean isRollbackOnly() { return rollback; }
        public void flush() { }
    }
    private static class Fixture {
        Map<Long, Stock> stocks = new LinkedHashMap<>();
        final List<SkuSelection> calls = new ArrayList<>();
        final Tx state = new Tx();
        int commits, rollbacks;
        Integer forcedRows;
        final AbstractPlatformTransactionManager manager;
        final OrderStockReservationService service;
        Fixture() {
            stocks.put(101L, new Stock(10, 4, 2, true));
            stocks.put(102L, new Stock(5, 0, 0, true));
            manager = new AbstractPlatformTransactionManager() {
                Map<Long, Stock> before;
                protected Object doGetTransaction() { return state; }
                protected boolean isExistingTransaction(Object transaction) { return state.active; }
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                    assertFalse(state.active); state.active = true; state.rollback = false;
                    before = new LinkedHashMap<>(stocks);
                }
                protected void doCommit(DefaultTransactionStatus status) { commits++; }
                protected void doRollback(DefaultTransactionStatus status) { stocks = before; rollbacks++; }
                protected void doSetRollbackOnly(DefaultTransactionStatus status) { state.rollback = true; }
                protected void doCleanupAfterCompletion(Object transaction) { state.active = false; state.rollback = false; }
            };
            var target = new OrderStockReservationService(new CheckoutItemNormalizer(), (id, quantity) -> {
                assertTrue(state.active);
                calls.add(new SkuSelection(id, quantity));
                if (forcedRows != null) return forcedRows;
                var stock = stocks.get(id);
                if (stock == null || !stock.sellable() || stock.version() == Long.MAX_VALUE
                        || quantity < 1 || quantity > 999 || stock.total() - stock.locked() < quantity) return 0;
                stocks.put(id, new Stock(stock.total(), stock.locked() + quantity, stock.version() + 1, true));
                return 1;
            });
            var interceptor = new TransactionInterceptor();
            interceptor.setTransactionManager(manager);
            interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
            interceptor.afterPropertiesSet();
            var proxy = new ProxyFactory(target); proxy.setProxyTargetClass(true); proxy.addAdvice(interceptor);
            service = (OrderStockReservationService) proxy.getProxy();
        }
        void order(Runnable action) { new TransactionTemplate(manager).executeWithoutResult(status -> action.run()); }
    }

    @Test void mandatoryRequiresAnOuterTransactionAndRejectsReadOnly() {
        var f = new Fixture();
        assertThrows(IllegalTransactionStateException.class,
                () -> f.service.reserve(List.of(new SkuSelection(101, 1))));
        var readOnly = new TransactionTemplate(f.manager); readOnly.setReadOnly(true);
        assertThrows(IllegalStateException.class, () -> readOnly.executeWithoutResult(status ->
                f.service.reserve(List.of(new SkuSelection(101, 1)))));
        assertTrue(f.calls.isEmpty()); assertEquals(0, f.commits);
    }
    @Test void normalizesDuplicatesAndReservesInSortedOrderWithoutCommittingIndependently() {
        var f = new Fixture();
        f.order(() -> {
            f.service.reserve(List.of(new SkuSelection(102, 2), new SkuSelection(101, 1), new SkuSelection(101, 2)));
            assertEquals(0, f.commits); assertTrue(f.state.active);
        });
        assertEquals(List.of(new SkuSelection(101, 3), new SkuSelection(102, 2)), f.calls);
        assertEquals(new Stock(10, 7, 3, true), f.stocks.get(101L));
        assertEquals(1, f.commits);
    }
    @Test void aLaterSkuFailureRestoresAllEarlierReservations() {
        var f = new Fixture(); var before = new LinkedHashMap<>(f.stocks);
        assertThrows(OrderStockUnavailableException.class, () -> f.order(() -> f.service.reserve(
                List.of(new SkuSelection(101, 2), new SkuSelection(102, 6)))));
        assertEquals(before, f.stocks); assertEquals(1, f.rollbacks); assertEquals(0, f.commits);
    }
    @Test void laterOrderFailureAlsoRollsBackACompletedReservationMethod() {
        var f = new Fixture(); var before = new LinkedHashMap<>(f.stocks);
        assertThrows(IllegalStateException.class, () -> f.order(() -> {
            f.service.reserve(List.of(new SkuSelection(101, 2)));
            throw new IllegalStateException("simulated order item write failure");
        }));
        assertEquals(before, f.stocks); assertEquals(1, f.rollbacks);
    }
    @Test void swallowingParticipatingFailureDoesNotTurnItIntoASuccessfulCommit() {
        var f = new Fixture();
        assertThrows(UnexpectedRollbackException.class, () -> f.order(() -> {
            try { f.service.reserve(List.of(new SkuSelection(101, 2), new SkuSelection(102, 6))); }
            catch (OrderStockUnavailableException ignored) { /* must still be rollback-only */ }
        }));
        assertEquals(4, f.stocks.get(101L).locked()); assertEquals(0, f.commits);
    }
    @Test void invalidMergedQuantityStopsBeforeAnyMapperWrite() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.order(() -> f.service.reserve(
                List.of(new SkuSelection(101, 999), new SkuSelection(101, 1)))));
        assertTrue(f.calls.isEmpty());
    }
    @Test void missingUnsellableAndExhaustedVersionAreFailures() {
        for (Stock stock : List.of(new Stock(10, 4, 2, false), new Stock(10, 4, Long.MAX_VALUE, true))) {
            var f = new Fixture(); f.stocks.put(101L, stock);
            assertThrows(OrderStockUnavailableException.class, () -> f.order(() -> f.service.reserve(List.of(new SkuSelection(101, 1)))));
        }
        var missing = new Fixture();
        assertThrows(OrderStockUnavailableException.class, () -> missing.order(() -> missing.service.reserve(List.of(new SkuSelection(999, 1)))));
    }
    @Test void aNewCallReservesAgainAndThisComponentIsNotRequestIdempotency() {
        var f = new Fixture();
        f.order(() -> f.service.reserve(List.of(new SkuSelection(101, 3))));
        f.order(() -> f.service.reserve(List.of(new SkuSelection(101, 3))));
        assertEquals(10, f.stocks.get(101L).locked());
        assertThrows(OrderStockUnavailableException.class, () -> f.order(() -> f.service.reserve(List.of(new SkuSelection(101, 1)))));
    }
    @Test void unexpectedAffectedRowsFailTheOrder() {
        var f = new Fixture(); f.forcedRows = 2;
        assertThrows(IllegalStateException.class, () -> f.order(() -> f.service.reserve(List.of(new SkuSelection(101, 1)))));
        assertEquals(0, f.commits);
    }
    @Test void sqlContainsAvailabilitySellabilityQuantityAndVersionGuards() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/OrderStockMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input, config, "stock", config.getSqlFragments()).parse();
        }
        var bound = config.getMappedStatement("com.yuan.mallportal.member.mapper.OrderStockMapper.reserveSellable")
                .getBoundSql(Map.of("skuId", 101L, "quantity", 3));
        String sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("s.stock - s.lock_stock >= ?"));
        assertTrue(sql.contains("s.lock_stock = s.lock_stock + ?"));
        assertTrue(sql.contains("s.version = s.version + 1"));
        assertTrue(sql.contains("p.publish_status = 1 AND p.delete_status = 0"));
        assertTrue(sql.contains("BETWEEN 1 AND 999")); assertTrue(sql.contains("s.version < 9223372036854775807"));
        assertEquals(List.of("quantity", "skuId", "quantity", "quantity"),
                bound.getParameterMappings().stream().map(p -> p.getProperty()).toList());
    }
}
