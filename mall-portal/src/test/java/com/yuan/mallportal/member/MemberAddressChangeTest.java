package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.MemberAddressChangeMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.MemberAddressChangeService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Real transaction interceptor, memory snapshot restoration, MockMvc and XML only; no database/Redis. */
class MemberAddressChangeTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private static MemberReceiveAddress row(long id, long owner, int status, String detail) {
        return new MemberReceiveAddress(id, owner, "sample", "00000000000", status, "", "p", "c", "r", detail);
    }
    private MemberAddressAddCommand command(int status) {
        return new MemberAddressAddCommand("sample", "00000000000", status, "", "p", "c", "r", "new");
    }
    private static class Fixture implements MemberAddressChangeMapper {
        Map<Long, MemberReceiveAddress> rows = new LinkedHashMap<>();
        boolean active, stale, rejectUpdate, badReadback, rejectDelete;
        int clears, updates, commits, rollbacks;
        final MemberAddressChangeService service;
        Fixture() {
            rows.put(1L, row(1, 8, 1, "old")); rows.put(2L, row(2, 8, 0, "new")); rows.put(3L, row(3, 9, 1, "other"));
            var tx = new AbstractPlatformTransactionManager() {
                Map<Long, MemberReceiveAddress> before;
                protected Object doGetTransaction() { return new Object(); }
                protected void doBegin(Object ignored, TransactionDefinition definition) {
                    assertFalse(active); before = new LinkedHashMap<>(rows); active = true;
                }
                protected void doCommit(DefaultTransactionStatus status) { commits++; active = false; }
                protected void doRollback(DefaultTransactionStatus status) { rows = before; rollbacks++; active = false; }
            };
            var advice = new TransactionInterceptor(); advice.setTransactionManager(tx);
            advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource()); advice.afterPropertiesSet();
            var proxy = new ProxyFactory(new MemberAddressChangeService(this));
            proxy.setProxyTargetClass(true); proxy.addAdvice(advice); service = (MemberAddressChangeService) proxy.getProxy();
        }
        public Long lockActiveMember(long memberId, long auth) {
            assertTrue(active); return stale || memberId != 8 || auth != 2 ? null : memberId;
        }
        public MemberReceiveAddress selectOwnedForUpdate(long memberId, long id) {
            assertTrue(active); var row = rows.get(id); return row != null && row.memberId() == memberId ? row : null;
        }
        public int clearOtherDefaults(long memberId, long id) {
            assertTrue(active); clears++; int count = 0;
            for (var entry : rows.entrySet()) {
                var r = entry.getValue();
                if (r.memberId() == memberId && r.id() != id && r.defaultStatus() == 1) {
                    entry.setValue(row(r.id(), r.memberId(), 0, r.detailAddress())); count++;
                }
            }
            return count;
        }
        public int updateOwned(long memberId, long id, MemberAddressAddCommand c) {
            assertTrue(active); updates++;
            if (rejectUpdate) return 0;
            rows.put(id, new MemberReceiveAddress(id, memberId, c.name(), c.phoneNumber(), c.defaultStatus(), c.postCode(),
                    c.province(), c.city(), c.region(), badReadback ? "corrupt" : c.detailAddress()));
            return 1;
        }
        public int deleteOwned(long memberId, long id) {
            assertTrue(active); var found = selectOwnedForUpdate(memberId, id);
            if (found == null) return 0; rows.remove(id); return rejectDelete ? 0 : 1;
        }
    }
    private MockMvc mvc(Fixture f, boolean loggedIn) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                if (!loggedIn) throw new MemberAccessRejectedException(); return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicMemberAddressChangeController(reader, f.service))
                .setControllerAdvice(new MemberAddressExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void switchingDefaultClearsOnlyOtherAddressesOfThisMember() {
        var f = new Fixture(); assertEquals(1, f.service.update(member, 2, command(1)));
        assertEquals(0, f.rows.get(1L).defaultStatus()); assertEquals(1, f.rows.get(2L).defaultStatus());
        assertEquals(1, f.rows.get(3L).defaultStatus()); assertEquals(1, f.commits); assertFalse(f.active);
    }
    @Test
    void existingDefaultWithIdenticalContentStillClearsOtherDefaultMarkers() {
        var f = new Fixture(); f.rows.put(2L, row(2, 8, 1, "new"));
        assertEquals(1, f.service.update(member, 2, command(1)));
        assertEquals(0, f.rows.get(1L).defaultStatus()); assertEquals(0, f.updates); assertEquals(1, f.clears);
    }
    @Test
    void updateFailureAndBadReadbackRestoreOldDefaultAndTarget() {
        for (boolean badRead : new boolean[]{false, true}) {
            var f = new Fixture(); f.rejectUpdate = !badRead; f.badReadback = badRead;
            var before = new LinkedHashMap<>(f.rows);
            assertThrows(IllegalStateException.class, () -> f.service.update(member, 2, command(1)));
            assertEquals(before, f.rows); assertEquals(1, f.rollbacks); assertEquals(0, f.commits);
        }
    }
    @Test
    void ordinaryEditDoesNotClearOtherDefaultsAndIdenticalEditIsAccepted() {
        var f = new Fixture(); assertEquals(1, f.service.update(member, 2, command(0)));
        assertEquals(0, f.updates); assertEquals(0, f.clears); assertEquals(1, f.rows.get(1L).defaultStatus());
    }
    @Test
    void foreignMissingAndStaleRequestsCannotClearDefaults() {
        var f = new Fixture();
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.update(member, 3, command(1)));
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.update(member, 99, command(1)));
        f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.update(member, 2, command(1)));
        assertEquals(0, f.clears); assertEquals(0, f.updates);
    }
    @Test
    void deleteIsPhysicalAndDoesNotChooseAnotherDefault() {
        var f = new Fixture(); assertEquals(1, f.service.delete(member, 1)); assertFalse(f.rows.containsKey(1L));
        assertEquals(0, f.rows.get(2L).defaultStatus());
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.delete(member, 1));
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.delete(member, 3));
    }
    @Test
    void deletionFailureRollsBackThePhysicalRemoval() {
        var f = new Fixture(); f.rejectDelete = true;
        assertThrows(IllegalStateException.class, () -> f.service.delete(member, 1));
        assertTrue(f.rows.containsKey(1L)); assertEquals(1, f.rollbacks);
    }
    @Test
    void mvcBindsCompleteUpdateAndMapsInvalidAnonymousOrMissingRequests() throws Exception {
        var json = new ObjectMapper(); var f = new Fixture(); var mvc = mvc(f, true);
        var response = mvc.perform(post("/member/address/update/2").contentType("application/json")
                .content(json.writeValueAsBytes(command(1)))).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        assertEquals(response.getHeader("X-Trace-Id"), json.readTree(response.getContentAsByteArray()).path("traceId").asText());
        assertEquals(400, mvc.perform(post("/member/address/update/2").contentType("application/json").content("{}"))
                .andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(post("/member/address/delete/invalid")).andReturn().getResponse().getStatus());
        assertEquals(404, mvc.perform(post("/member/address/delete/3")).andReturn().getResponse().getStatus());
        assertEquals(401, mvc(new Fixture(), false).perform(post("/member/address/delete/1"))
                .andReturn().getResponse().getStatus());
    }
    @Test
    void xmlReusesReadMappingAndKeepsOwnershipInEveryMutation() throws Exception {
        var config = new Configuration();
        for (String resource : new String[]{"mapper/MemberAddressMapper.xml", "mapper/MemberAddressChangeMapper.xml"}) {
            try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertNotNull(input); new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        String prefix = "com.yuan.mallportal.member.mapper.MemberAddressChangeMapper.";
        var args = Map.of("memberId", 8L, "authVersion", 2L, "id", 2L, "command", command(1));
        String lock = config.getMappedStatement(prefix + "lockActiveMember").getBoundSql(args).getSql();
        assertTrue(lock.contains("auth_version = ?")); assertTrue(lock.contains("FOR UPDATE"));
        for (String method : new String[]{"selectOwnedForUpdate", "clearOtherDefaults", "updateOwned", "deleteOwned"}) {
            String sql = config.getMappedStatement(prefix + method).getBoundSql(args).getSql();
            assertTrue(sql.contains("WHERE member_id = ?"));
        }
        assertTrue(config.getMappedStatement(prefix + "clearOtherDefaults").getBoundSql(args).getSql().contains("id != ?"));
    }
}
