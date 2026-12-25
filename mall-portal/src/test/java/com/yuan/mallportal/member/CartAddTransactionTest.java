package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.web.CartAddCommand;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import static org.junit.jupiter.api.Assertions.*;

/** Real Spring transaction advice with a recording manager, no JDBC or Redis. */
class CartAddTransactionTest {
    private static class Transactions extends AbstractPlatformTransactionManager {
        boolean active;
        int commits, rollbacks;
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object tx, TransactionDefinition definition) {
            assertFalse(definition.isReadOnly()); active = true;
        }
        @Override protected void doCommit(DefaultTransactionStatus status) { commits++; }
        @Override protected void doRollback(DefaultTransactionStatus status) { rollbacks++; }
        @Override protected void doCleanupAfterCompletion(Object transaction) { active = false; }
    }

    private static class Fixture implements MemberCartAddMapper {
        final Transactions tx = new Transactions();
        CartItem row;
        boolean inactive, rejectWrite, corruptResult;
        int inserts, increments;
        final CartAddService service;
        Fixture() {
            var interceptor = new TransactionInterceptor();
            interceptor.setTransactionManager(tx);
            interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
            interceptor.afterPropertiesSet();
            var proxy = new ProxyFactory(new CartAddService(this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(interceptor);
            service = (CartAddService) proxy.getProxy();
        }
        public Long lockActiveMember(long memberId, long version) {
            assertTrue(tx.active); return inactive ? null : memberId;
        }
        public CartItem selectItemForUpdate(long memberId, long skuId) {
            assertTrue(tx.active);
            if (corruptResult && inserts + increments > 0) return null;
            return row;
        }
        public int insertItem(long memberId, long version, long skuId, int quantity) {
            assertTrue(tx.active); inserts++;
            if (rejectWrite) return 0;
            row = new CartItem(201, memberId, skuId, quantity, 1, 0); return 1;
        }
        public int incrementQuantity(long memberId, long version, long skuId, int quantity) {
            assertTrue(tx.active); increments++;
            if (rejectWrite) return 0;
            row = new CartItem(row.id(), memberId, skuId, row.quantity() + quantity, row.checked(), row.version() + 1);
            return 1;
        }
    }
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);

    @Test
    void firstAddCommitsAndRepeatedAddAccumulatesPreservingSelection() {
        var f = new Fixture();
        assertEquals(3, f.service.add(member, new CartAddCommand(101L, 3)).quantity());
        f.row = new CartItem(201, 8, 101, 3, 0, 0);
        var result = f.service.add(member, new CartAddCommand(101L, 2));
        assertEquals(5, result.quantity()); assertEquals(1, result.version()); assertEquals(0, result.checked());
        assertEquals(1, f.inserts); assertEquals(1, f.increments);
        assertEquals(2, f.tx.commits); assertEquals(0, f.tx.rollbacks); assertFalse(f.tx.active);
    }

    @Test
    void inactiveMemberOrQuantityLimitRollsBackBeforeWrite() {
        var f = new Fixture(); f.inactive = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.add(member, new CartAddCommand(101L, 1)));
        f.inactive = false; f.row = new CartItem(201, 8, 101, 998, 1, 0);
        assertThrows(CartConflictException.class, () -> f.service.add(member, new CartAddCommand(101L, 3)));
        assertEquals(0, f.inserts + f.increments); assertEquals(2, f.tx.rollbacks); assertEquals(0, f.tx.commits);
    }

    @Test
    void zeroRowsAndPostWriteMismatchTriggerRollbackAdvice() {
        var rejected = new Fixture(); rejected.rejectWrite = true;
        assertThrows(CartConflictException.class, () -> rejected.service.add(member, new CartAddCommand(101L, 1)));
        assertEquals(1, rejected.tx.rollbacks); assertEquals(0, rejected.tx.commits);
        var corrupted = new Fixture(); corrupted.corruptResult = true;
        assertThrows(IllegalStateException.class, () -> corrupted.service.add(member, new CartAddCommand(101L, 1)));
        assertEquals(1, corrupted.tx.rollbacks); assertEquals(0, corrupted.tx.commits); assertFalse(corrupted.tx.active);
    }
}
