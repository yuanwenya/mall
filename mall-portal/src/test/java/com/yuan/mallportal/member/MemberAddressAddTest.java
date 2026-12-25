package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Standalone MVC and in-memory persistence adapters; no server, JDBC or Redis connection. */
class MemberAddressAddTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private MemberAddressAddCommand command(int status) {
        return new MemberAddressAddCommand(" 学习收件人 ", "00000000000", status, null,
                "学习省", "学习市", "学习区", " 学习路1号 ");
    }
    private static class Fixture implements MemberAddressWriteMapper, MemberAddressMapper {
        final List<MemberReceiveAddress> rows = new ArrayList<>();
        boolean stale, revokeBeforeWrite;
        int attempted;
        Integer forced;
        final MemberAddressAddService add;
        final MemberAddressService read;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null || identity.id() != 8) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1000, 2);
                }
            };
            add = new MemberAddressAddService(accounts, this); read = new MemberAddressService(accounts, this);
        }
        public int insertOwned(long memberId, long auth, MemberAddressAddCommand c) {
            attempted++; assertEquals(8, memberId); assertEquals(2, auth);
            if (forced != null) return forced;
            if (revokeBeforeWrite) return 0;
            rows.add(new MemberReceiveAddress(42 + rows.size(), memberId, c.name(), c.phoneNumber(), c.defaultStatus(),
                    c.postCode(), c.province(), c.city(), c.region(), c.detailAddress()));
            return 1;
        }
        public List<MemberReceiveAddress> selectByMemberId(long memberId) {
            return rows.stream().filter(row -> row.memberId() == memberId).toList();
        }
        public MemberReceiveAddress selectOwned(long memberId, long id) {
            return rows.stream().filter(row -> row.memberId() == memberId && row.id() == id).findFirst().orElse(null);
        }
    }
    private MockMvc mvc(Fixture f) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
                if (!"Bearer test-only-member".equals(request.getHeader("Authorization"))) throw new MemberAccessRejectedException();
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicMemberAddressAddController(reader, f.add),
                        new PublicMemberAddressController(reader, f.read))
                .setControllerAdvice(new MemberAddressExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void commandNormalizesRequiredTextAndOptionalPostalCode() {
        var c = command(0); assertEquals("学习收件人", c.name());
        assertEquals("学习路1号", c.detailAddress()); assertEquals("", c.postCode());
        assertThrows(IllegalArgumentException.class, () -> new MemberAddressAddCommand(" ", "1", 0, "", "p", "c", "r", "d"));
        assertThrows(IllegalArgumentException.class, () -> command(2));
        assertThrows(IllegalArgumentException.class, () -> new MemberAddressAddCommand("a", "1", null, "", "p", "c", "r", "d"));
        assertThrows(IllegalArgumentException.class, () -> new MemberAddressAddCommand("a", "1", 0, "x".repeat(13), "p", "c", "r", "d"));
        assertThrows(IllegalArgumentException.class, () -> new MemberAddressAddCommand("a", "1", 0, "", "p", "c", "r", "x".repeat(256)));
    }
    @Test
    void addUsesVerifiedMemberAndReturnsCountInsteadOfGeneratedId() {
        var f = new Fixture(); assertEquals(1, f.add.add(member, command(0)));
        var result = f.read.list(member); assertEquals(42, result.get(0).id());
        assertEquals(8, result.get(0).memberId()); assertEquals("学习收件人", result.get(0).name());
    }
    @Test
    void staleAccountStopsBeforeInsertAndWriteTimeRevocationCannotInsert() {
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.add.add(member, command(0)));
        assertEquals(0, f.attempted);
        f.stale = false; f.revokeBeforeWrite = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.add.add(member, command(0)));
        assertTrue(f.rows.isEmpty());
    }
    @Test
    void unexpectedAffectedRowCountIsNotReportedAsSuccess() {
        var f = new Fixture(); f.forced = 2;
        assertThrows(IllegalStateException.class, () -> f.add.add(member, command(0)));
        assertThrows(IllegalArgumentException.class, () -> f.add.add(member, null));
    }
    @Test
    void repeatedAddCreatesAnotherRowAndDoesNotClearExistingDefaults() {
        var f = new Fixture(); f.add.add(member, command(1)); f.add.add(member, command(1));
        assertEquals(2, f.rows.size()); assertTrue(f.rows.stream().allMatch(row -> row.defaultStatus() == 1));
    }
    @Test
    void httpCanAddThenReadListAndDetailWithSameIdentity() throws Exception {
        var f = new Fixture(); var mvc = mvc(f); var json = new ObjectMapper();
        var response = mvc.perform(post("/member/address/add").header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content(json.writeValueAsBytes(command(0)))).andReturn().getResponse();
        assertEquals(200, response.getStatus()); var body = json.readTree(response.getContentAsByteArray());
        assertEquals(1, body.path("data").asInt());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        var list = mvc.perform(get("/member/address/list").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse();
        assertEquals(42, json.readTree(list.getContentAsByteArray()).path("data").get(0).path("id").asLong());
        assertEquals(200, mvc.perform(get("/member/address/42").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse().getStatus());
    }
    @Test
    void malformedBodyMissingSessionAndRevokedAccountReturnFailureWithoutData() throws Exception {
        var f = new Fixture(); var mvc = mvc(f); var json = new ObjectMapper();
        for (String body : List.of("{}", "{", "null")) {
            assertEquals(400, mvc.perform(post("/member/address/add").header("Authorization", "Bearer test-only-member")
                    .contentType("application/json").content(body)).andReturn().getResponse().getStatus());
        }
        assertEquals(401, mvc.perform(post("/member/address/add").contentType("application/json")
                .content(json.writeValueAsBytes(command(0)))).andReturn().getResponse().getStatus());
        f.revokeBeforeWrite = true;
        assertEquals(401, mvc.perform(post("/member/address/add").header("Authorization", "Bearer test-only-member")
                .contentType("application/json").content(json.writeValueAsBytes(command(0))))
                .andReturn().getResponse().getStatus());
        assertTrue(f.rows.isEmpty());
    }
    @Test
    void xmlInsertBindsOnlySessionOwnershipAndValidatedCommand() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberAddressWriteMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input, config, "address-write", config.getSqlFragments()).parse();
        }
        var bound = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberAddressWriteMapper.insertOwned")
                .getBoundSql(Map.of("memberId", 8L, "authVersion", 2L, "command", command(0)));
        String sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("SELECT m.id,"));
        assertTrue(sql.contains("WHERE m.id = ? AND m.status = 1 AND m.auth_version = ?"));
        var properties = bound.getParameterMappings().stream().map(p -> p.getProperty()).toList();
        assertTrue(properties.contains("command.detailAddress")); assertTrue(properties.contains("memberId"));
        assertFalse(properties.contains("command.memberId")); assertFalse(properties.contains("command.id"));
    }
}
