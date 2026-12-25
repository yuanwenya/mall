package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.PublicCartAddExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicCartCheckedController;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartCheckedCommand;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Offline proxies, in-memory state and XML parsing only. No Spring application, JDBC or Redis. */
class CartCheckedTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);

    private static class Fixture implements MemberCartAddMapper, CartCheckedMapper {
        CartItem row = new CartItem(201, 8, 101, 3, 1, 3);
        CartItem before;
        boolean active, stale, reject, corrupt;
        int writes, commits, rollbacks;
        final CartCheckedService service;
        Fixture() {
            var tx = new AbstractPlatformTransactionManager() {
                protected Object doGetTransaction() { return new Object(); }
                protected void doBegin(Object ignored, TransactionDefinition definition) {
                    assertFalse(active); active = true; before = row;
                }
                protected void doCommit(DefaultTransactionStatus status) { commits++; active = false; }
                protected void doRollback(DefaultTransactionStatus status) { row = before; rollbacks++; active = false; }
            };
            var advice = new TransactionInterceptor(); advice.setTransactionManager(tx);
            advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource()); advice.afterPropertiesSet();
            var proxy = new ProxyFactory(new CartCheckedService(this, this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(advice); service = (CartCheckedService) proxy.getProxy();
        }
        public Long lockActiveMember(long id, long auth) {
            assertTrue(active); return stale || id != 8 || auth != 2 ? null : id;
        }
        public CartItem selectOwnedForUpdate(long memberId, long id) {
            assertTrue(active);
            return row != null && row.id() == id && row.memberId() == memberId ? row : null;
        }
        public int updateChecked(long memberId, long auth, long id, int checked, long version) {
            var old = selectOwnedForUpdate(memberId, id);
            if (reject || old == null || old.version() != version) return 0;
            writes++;
            row = new CartItem(id, memberId, old.skuId(), old.quantity() + (corrupt ? 1 : 0), checked, version + 1);
            return 1;
        }
        public CartItem selectItemForUpdate(long member, long sku) { throw new AssertionError("unused"); }
        public int incrementQuantity(long member, long auth, long sku, int qty) { throw new AssertionError("unused"); }
        public int insertItem(long member, long auth, long sku, int qty) { throw new AssertionError("unused"); }
    }

    @Test
    void changingSelectionPreservesSkuQuantityAndAdvancesVersion() {
        var f = new Fixture();
        assertEquals(new CartItem(201, 8, 101, 3, 0, 4),
                f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        assertEquals(1, f.commits); assertEquals(1, f.writes); assertFalse(f.active);
        assertEquals(1, f.service.change(member, new CartCheckedCommand(201L, 1, 4L)).checked());
        assertEquals(5, f.row.version());
    }

    @Test
    void sameStateDoesNotWriteButStaleRetryStillConflicts() {
        var f = new Fixture();
        var result = f.service.change(member, new CartCheckedCommand(201L, 1, 3L));
        assertEquals(3, result.version()); assertEquals(0, f.writes);
        f.service.change(member, new CartCheckedCommand(201L, 0, 3L));
        assertThrows(CartConflictException.class,
                () -> f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        assertEquals(1, f.writes); assertEquals(0, f.row.checked());
    }

    @Test
    void missingForeignOldAndExpiredRequestsCannotChangeState() {
        var f = new Fixture();
        assertThrows(CartConflictException.class, () -> f.service.change(member, new CartCheckedCommand(999L, 0, 3L)));
        assertThrows(CartConflictException.class, () -> f.service.change(member, new CartCheckedCommand(201L, 0, 2L)));
        f.row = new CartItem(201, 9, 101, 3, 1, 3);
        assertThrows(CartConflictException.class, () -> f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        f.stale = true;
        assertThrows(MemberAccessRejectedException.class,
                () -> f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        assertEquals(0, f.writes);
    }

    @Test
    void failedUpdateAndBadReadbackRollbackAndVersionCannotOverflow() {
        var f = new Fixture(); f.reject = true;
        assertThrows(CartConflictException.class, () -> f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        f.reject = false; f.corrupt = true;
        assertThrows(IllegalStateException.class, () -> f.service.change(member, new CartCheckedCommand(201L, 0, 3L)));
        assertEquals(new CartItem(201, 8, 101, 3, 1, 3), f.row); assertEquals(2, f.rollbacks);
        f.row = new CartItem(201, 8, 101, 3, 1, Long.MAX_VALUE);
        assertThrows(CartConflictException.class,
                () -> f.service.change(member, new CartCheckedCommand(201L, 0, Long.MAX_VALUE)));
    }

    @Test
    void existingQuoteSelectionSeesOnlyCurrentlyCheckedRows() {
        var f = new Fixture();
        var accounts = new MemberAccountService(null) {
            @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                return new MemberAccount(8, "sample", 1, 1000, 2);
            }
        };
        var selection = new CartSelectionService(accounts, id -> f.row.checked() == 1 ? List.of(f.row) : List.of());
        assertEquals(101, selection.loadSelected(member).get(0).skuId());
        f.service.change(member, new CartCheckedCommand(201L, 0, 3L));
        assertThrows(IllegalArgumentException.class, () -> selection.loadSelected(member));
        f.service.change(member, new CartCheckedCommand(201L, 1, 4L));
        assertEquals(3, selection.loadSelected(member).get(0).quantity());
    }

    @Test
    void httpRequiresValidFieldsAndSessionAndReturnsConflictForOldVersion() throws Exception {
        var f = new Fixture();
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() { return member; }
        };
        var mvc = MockMvcBuilders.standaloneSetup(new PublicCartCheckedController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
        String path = "/cart/update/checked";
        assertEquals(200, mvc.perform(post(path).contentType("application/json")
                .content("{\"cartItemId\":201,\"checked\":0,\"version\":3}")).andReturn().getResponse().getStatus());
        assertEquals(409, mvc.perform(post(path).contentType("application/json")
                .content("{\"cartItemId\":201,\"checked\":1,\"version\":3}")).andReturn().getResponse().getStatus());
        for (String body : List.of("{\"cartItemId\":201,\"checked\":0}",
                "{\"cartItemId\":201,\"checked\":2,\"version\":4}")) {
            assertEquals(400, mvc.perform(post(path).contentType("application/json").content(body))
                    .andReturn().getResponse().getStatus());
        }
        var missing = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() { throw new MemberAccessRejectedException(); }
        };
        var anonymous = MockMvcBuilders.standaloneSetup(new PublicCartCheckedController(missing, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).build();
        assertEquals(401, anonymous.perform(post(path).contentType("application/json")
                .content("{\"cartItemId\":201,\"checked\":1,\"version\":4}")).andReturn().getResponse().getStatus());
    }

    @Test
    void xmlParsesAndContainsOwnershipSoftDeleteAccountAndVersionGuards() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/CartCheckedMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input, config, "checked", config.getSqlFragments()).parse();
        }
        String prefix = "com.yuan.mallportal.member.mapper.CartCheckedMapper.";
        var params = Map.of("memberId", 8L, "authVersion", 2L, "cartItemId", 201L, "checked", 0, "version", 3L);
        String select = config.getMappedStatement(prefix + "selectOwnedForUpdate").getBoundSql(params).getSql();
        assertTrue(select.contains("member_id = ? AND delete_status = 0")); assertTrue(select.contains("FOR UPDATE"));
        String update = config.getMappedStatement(prefix + "updateChecked").getBoundSql(params).getSql();
        assertTrue(update.contains("c.member_id = ? AND c.delete_status = 0"));
        assertTrue(update.contains("c.version = ?")); assertTrue(update.contains("m.auth_version = ?"));
        assertTrue(update.contains("c.version = c.version + 1"));
    }
}
