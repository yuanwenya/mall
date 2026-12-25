package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.CartSkuChangeService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartSkuChangeCommand;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Spring transaction advice over a snapshot-capable in-memory fixture; no JDBC/Redis. */
class CartSkuChangeTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private final CartSkuChangeCommand command = new CartSkuChangeCommand(201L, 102L, 1L);
    private static class Fixture implements MemberCartAddMapper, CartSkuChangeMapper {
        Map<Long, CartItem> rows = new HashMap<>();
        Set<Long> deleted = new HashSet<>();
        boolean rejectTarget, stale;
        int writes, commits, rollbacks;
        boolean active;
        final CartSkuChangeService service;
        Fixture() {
            rows.put(201L, new CartItem(201, 8, 101, 3, 0, 1));
            var tx = new AbstractPlatformTransactionManager() {
                Map<Long, CartItem> before; Set<Long> beforeDeleted;
                protected Object doGetTransaction() { return new Object(); }
                protected void doBegin(Object t, TransactionDefinition d) {
                    assertFalse(d.isReadOnly()); active = true;
                    before = new HashMap<>(rows); beforeDeleted = new HashSet<>(deleted);
                }
                protected void doCommit(DefaultTransactionStatus s) { commits++; }
                protected void doRollback(DefaultTransactionStatus s) { rollbacks++; rows = before; deleted = beforeDeleted; }
                protected void doCleanupAfterCompletion(Object t) { active = false; }
            };
            var advice = new TransactionInterceptor(); advice.setTransactionManager(tx);
            advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource()); advice.afterPropertiesSet();
            var proxy = new ProxyFactory(new CartSkuChangeService(this, this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(advice); service = (CartSkuChangeService) proxy.getProxy();
        }
        public Long lockActiveMember(long id, long version) { assertTrue(active); return stale ? null : id; }
        public CartItem selectOwnedItemForUpdate(long member, long id) {
            assertTrue(active); var row = rows.get(id);
            return row != null && row.memberId() == member && !deleted.contains(id) ? row : null;
        }
        public CartItem selectItemForUpdate(long member, long sku) {
            assertTrue(active);
            return rows.values().stream().filter(r -> r.memberId() == member && r.skuId() == sku && !deleted.contains(r.id()))
                    .findFirst().orElse(null);
        }
        public Long selectTargetProduct(long oldSku, long newSku) {
            assertTrue(active); return oldSku == 101 && (newSku == 101 || newSku == 102) ? 1L : null;
        }
        public int deleteSource(long member, long id, long version) {
            var row = selectOwnedItemForUpdate(member, id);
            if (row == null || row.version() != version) return 0;
            writes++; deleted.add(id); return 1;
        }
        public int insertTarget(long member, long auth, long oldSku, long newSku, int quantity, int checked) {
            assertTrue(active); writes++;
            if (rejectTarget) return 0;
            rows.put(300L, new CartItem(300, member, newSku, quantity, checked, 0)); return 1;
        }
        public int incrementQuantity(long member, long auth, long sku, int quantity) {
            var row = selectItemForUpdate(member, sku); writes++;
            if (rejectTarget) return 0;
            rows.put(row.id(), new CartItem(row.id(), member, sku, row.quantity() + quantity, row.checked(), row.version() + 1));
            return 1;
        }
        public int insertItem(long member, long auth, long sku, int qty) { throw new AssertionError("unused"); }
    }
    private MockMvc mvc(Fixture f, boolean loggedIn) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                if (!loggedIn) throw new MemberAccessRejectedException();
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicCartSkuChangeController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void newTargetPreservesQuantityAndSelectionWithNewId() {
        var f = new Fixture(); var result = f.service.change(member, command);
        assertEquals(new CartItem(300, 8, 102, 3, 0, 0), result);
        assertEquals(Set.of(201L), f.deleted); assertEquals(1, f.commits); assertFalse(f.active);
    }
    @Test
    void existingTargetMergesAndAdvancesItsVersion() {
        var f = new Fixture(); f.rows.put(202L, new CartItem(202, 8, 102, 2, 1, 7));
        assertEquals(new CartItem(202, 8, 102, 5, 1, 8), f.service.change(member, command));
        assertEquals(Set.of(201L), f.deleted);
    }
    @Test
    void sameSkuIsNoOpAfterIdentityAndVersionChecks() {
        var f = new Fixture();
        assertEquals(f.rows.get(201L), f.service.change(member, new CartSkuChangeCommand(201L, 101L, 1L)));
        assertEquals(0, f.writes); assertTrue(f.deleted.isEmpty());
    }
    @Test
    void staleForeignOrDifferentProductRequestCannotWrite() {
        for (var input : List.of(new CartSkuChangeCommand(201L, 102L, 0L),
                new CartSkuChangeCommand(999L, 102L, 1L), new CartSkuChangeCommand(201L, 103L, 1L))) {
            var f = new Fixture();
            assertThrows(CartConflictException.class, () -> f.service.change(member, input));
            assertEquals(0, f.writes); assertEquals(1, f.rollbacks);
        }
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.change(member, command));
        assertEquals(0, f.writes);
    }
    @Test
    void mergeOverflowIsRejectedAndTargetFailureRestoresSource() {
        var full = new Fixture(); full.rows.put(202L, new CartItem(202, 8, 102, 998, 1, 0));
        assertThrows(CartConflictException.class, () -> full.service.change(member, command));
        assertEquals(0, full.writes);
        var failed = new Fixture(); failed.rejectTarget = true;
        assertThrows(CartConflictException.class, () -> failed.service.change(member, command));
        assertEquals(1, failed.rollbacks); assertEquals(0, failed.commits);
        assertTrue(failed.deleted.isEmpty()); assertEquals(3, failed.rows.get(201L).quantity());
        assertFalse(failed.rows.containsKey(300L));
    }
    @Test
    void httpBindsVersionAndDoesNotAcceptMissingFieldsOrIdentity() throws Exception {
        var f = new Fixture();
        assertEquals(200, mvc(f, true).perform(post("/cart/update/attr").contentType("application/json")
                .content("{\"cartItemId\":201,\"skuId\":102,\"version\":1}")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc(new Fixture(), true).perform(post("/cart/update/attr").contentType("application/json")
                .content("{\"cartItemId\":201,\"skuId\":102}")).andReturn().getResponse().getStatus());
        assertEquals(401, mvc(new Fixture(), false).perform(post("/cart/update/attr").contentType("application/json")
                .content("{\"cartItemId\":201,\"skuId\":102,\"version\":1}")).andReturn().getResponse().getStatus());
    }
    @Test
    void xmlKeepsOwnershipVersionSoftDeleteAndSameProductGuards() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/CartSkuChangeMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input, config, "sku-change", config.getSqlFragments()).parse();
        }
        String prefix = "com.yuan.mallportal.member.mapper.CartSkuChangeMapper.";
        var args = Map.of("memberId", 8L, "cartItemId", 201L, "version", 1L, "sourceSkuId", 101L,
                "targetSkuId", 102L, "quantity", 3, "checked", 0, "authVersion", 2L);
        String owned = config.getMappedStatement(prefix + "selectOwnedItemForUpdate").getBoundSql(args).getSql();
        assertTrue(owned.contains("member_id = ? AND delete_status = 0")); assertTrue(owned.contains("FOR UPDATE"));
        String deleted = config.getMappedStatement(prefix + "deleteSource").getBoundSql(args).getSql();
        assertTrue(deleted.contains("version = ? AND delete_status = 0"));
        String inserted = config.getMappedStatement(prefix + "insertTarget").getBoundSql(args).getSql();
        assertTrue(inserted.contains("target.product_id = old_sku.product_id"));
        assertTrue(inserted.contains("m.auth_version = ?")); assertTrue(inserted.contains("target.status = 1"));
    }
}
