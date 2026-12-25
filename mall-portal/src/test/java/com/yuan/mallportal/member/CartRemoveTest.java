package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.PublicCartAddExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicCartRemoveController;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.CartRemoveService;
import com.yuan.mallportal.member.session.MemberSessionReader;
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

/** Offline only: recording transaction manager, in-memory rows, MVC and XML parsing. */
class CartRemoveTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private static class Tx extends AbstractPlatformTransactionManager {
        boolean active; int commits, rollbacks;
        protected Object doGetTransaction() { return new Object(); }
        protected void doBegin(Object t, TransactionDefinition d) { assertFalse(d.isReadOnly()); active = true; }
        protected void doCommit(DefaultTransactionStatus s) { commits++; }
        protected void doRollback(DefaultTransactionStatus s) { rollbacks++; }
        protected void doCleanupAfterCompletion(Object t) { active = false; }
    }
    private static class Fixture implements MemberCartAddMapper, MemberCartRemoveMapper {
        final Tx tx = new Tx();
        final Map<Long, Long> owners = Map.of(201L, 8L, 202L, 8L, 203L, 9L);
        final Set<Long> deleted = new HashSet<>();
        boolean stale;
        int writes;
        final CartRemoveService service;
        Fixture() {
            var advice = new TransactionInterceptor();
            advice.setTransactionManager(tx);
            advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
            advice.afterPropertiesSet();
            var proxy = new ProxyFactory(new CartRemoveService(this, this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(advice);
            service = (CartRemoveService) proxy.getProxy();
        }
        public Long lockActiveMember(long id, long version) { assertTrue(tx.active); return stale ? null : id; }
        public CartItem selectItemForUpdate(long member, long sku) { throw new AssertionError("unused"); }
        public int insertItem(long member, long version, long sku, int qty) { throw new AssertionError("unused"); }
        public int incrementQuantity(long member, long version, long sku, int qty) { throw new AssertionError("unused"); }
        public int softDeleteByIds(long memberId, List<Long> ids) {
            assertTrue(tx.active); writes++; int count = 0;
            for (Long id : ids) if (Objects.equals(owners.get(id), memberId) && deleted.add(id)) count++;
            return count;
        }
        public int softDeleteAll(long memberId) { return softDeleteByIds(memberId, new ArrayList<>(owners.keySet())); }
    }
    private MockMvc mvc(Fixture f, boolean loggedIn) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                if (!loggedIn) throw new MemberAccessRejectedException();
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicCartRemoveController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void selectedDeleteIsTransactionalOwnedAndDeduplicated() {
        var f = new Fixture();
        assertEquals(1, f.service.delete(member, List.of(201L, 201L, 203L, 999L)));
        assertEquals(Set.of(201L), f.deleted); assertEquals(1, f.tx.commits); assertFalse(f.tx.active);
        assertEquals(0, f.service.delete(member, List.of(201L)));
    }
    @Test
    void clearOnlyAffectsCurrentMembersActiveRowsAndMayReturnZero() {
        var f = new Fixture();
        assertEquals(2, f.service.clear(member)); assertEquals(Set.of(201L, 202L), f.deleted);
        assertEquals(0, f.service.clear(member)); assertFalse(f.deleted.contains(203L));
    }
    @Test
    void invalidIdsAndStaleIdentityRollbackWithoutWriting() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.service.delete(member, List.of()));
        assertThrows(IllegalArgumentException.class, () -> f.service.delete(member, List.of(-1L)));
        f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.clear(member));
        assertEquals(0, f.writes); assertEquals(3, f.tx.rollbacks); assertEquals(0, f.tx.commits);
    }
    @Test
    void httpParametersAndIdentityFailuresMapWithoutExecutingDelete() throws Exception {
        var f = new Fixture(); var mvc = mvc(f, true);
        for (String path : new String[]{"/cart/delete", "/cart/delete?ids=bad", "/cart/delete?ids=0"}) {
            assertEquals(400, mvc.perform(post(path)).andReturn().getResponse().getStatus());
        }
        assertEquals(401, mvc(f, false).perform(post("/cart/clear")).andReturn().getResponse().getStatus());
        assertEquals(0, f.writes);
    }
    @Test
    void deleteAndClearHttpReturnChangedCountWithoutRemovingForeignRows() throws Exception {
        var f = new Fixture(); var mvc = mvc(f, true);
        var first = mvc.perform(post("/cart/delete?ids=201,203")).andReturn().getResponse();
        assertEquals(200, first.getStatus()); assertNotNull(first.getHeader("X-Trace-Id"));
        assertEquals(Set.of(201L), f.deleted);
        assertEquals(200, mvc.perform(post("/cart/clear")).andReturn().getResponse().getStatus());
        assertEquals(Set.of(201L, 202L), f.deleted);
    }
    @Test
    void sqlHasOwnershipActiveGuardAndEmptyIdsCannotClearAll() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberCartRemoveMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "remove", config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCartRemoveMapper.softDeleteByIds");
        String sql = statement.getBoundSql(Map.of("memberId", 8L, "ids", List.of(201L))).getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("SET delete_status = 1")); assertTrue(sql.contains("member_id = ? AND delete_status = 0"));
        assertTrue(sql.contains("id IN"));
        assertTrue(statement.getBoundSql(Map.of("memberId", 8L, "ids", List.of())).getSql().contains("AND 1 = 0"));
        for (String resource : List.of("MemberCartAddMapper.xml", "MemberCartWriteMapper.xml", "MemberCartMapper.xml", "MemberCartListMapper.xml")) {
            try (var input = getClass().getClassLoader().getResourceAsStream("mapper/" + resource)) {
                assertNotNull(input);
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        for (String id : List.of("MemberCartAddMapper.selectItemForUpdate", "MemberCartAddMapper.incrementQuantity",
                "MemberCartWriteMapper.updateQuantity", "MemberCartMapper.selectChecked", "MemberCartListMapper.selectByMemberId")) {
            assertTrue(config.getMappedStatement("com.yuan.mallportal.member.mapper." + id).getBoundSql(
                    Map.of("memberId", 8L, "skuId", 101L, "authVersion", 2L, "quantity", 1, "cartItemId", 201L, "expectedVersion", 0L))
                    .getSql().contains("delete_status = 0"), id);
        }
    }
}
