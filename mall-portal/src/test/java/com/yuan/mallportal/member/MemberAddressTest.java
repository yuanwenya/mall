package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.CartWriteApiConfiguration;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.MemberAddressMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Offline service/MVC/XML/mapper factory checks; no application context, JDBC or Redis connection. */
class MemberAddressTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private static MemberReceiveAddress row(long id, long owner) {
        return new MemberReceiveAddress(id, owner, "学习收件人", "00000000000", 0, "",
                "学习省", "学习市", "学习区", "学习路1号");
    }
    private static class Fixture implements MemberAddressMapper {
        List<MemberReceiveAddress> rows = List.of(row(1, 8));
        MemberReceiveAddress forced;
        boolean stale, broken;
        int queries;
        final MemberAddressService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null || identity.id() != 8) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1000, 2);
                }
            };
            service = new MemberAddressService(accounts, this);
        }
        public List<MemberReceiveAddress> selectByMemberId(long memberId) {
            assertEquals(8, memberId); queries++;
            if (broken) throw new IllegalStateException("private-query-detail");
            return rows;
        }
        public MemberReceiveAddress selectOwned(long memberId, long id) {
            queries++;
            if (forced != null) return forced;
            return rows.stream().filter(r -> r.id() == id && r.memberId() == memberId).findFirst().orElse(null);
        }
    }
    private MockMvc mvc(Fixture f) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
                if (!"Bearer test-only-member".equals(request.getHeader("Authorization"))) {
                    throw new MemberAccessRejectedException();
                }
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicMemberAddressController(reader, f.service))
                .setControllerAdvice(new MemberAddressExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void listReturnsImmutableOwnRowsAndAllowsAnEmptyList() {
        var f = new Fixture();
        var result = f.service.list(member);
        assertEquals(List.of(row(1, 8)), result);
        assertThrows(UnsupportedOperationException.class, () -> result.add(row(2, 8)));
        f.rows = List.of(); assertTrue(f.service.list(member).isEmpty());
    }
    @Test
    void malformedOrForeignMapperResultsAreServerErrors() {
        var f = new Fixture(); f.rows = null;
        assertThrows(IllegalStateException.class, () -> f.service.list(member));
        f.rows = List.of(row(1, 9));
        assertThrows(IllegalStateException.class, () -> f.service.list(member));
        f.forced = row(2, 8);
        assertThrows(IllegalStateException.class, () -> f.service.getItem(member, 1));
        f.forced = row(1, 9);
        assertThrows(IllegalStateException.class, () -> f.service.getItem(member, 1));
    }
    @Test
    void detailReturnsOwnedAddressAndHidesMissingOrForeignIds() {
        var f = new Fixture(); f.rows = List.of(row(1, 8), row(2, 9));
        assertEquals(row(1, 8), f.service.getItem(member, 1));
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.getItem(member, 2));
        assertThrows(MemberAddressNotFoundException.class, () -> f.service.getItem(member, 99));
    }
    @Test
    void staleAccountAndInvalidIdStopBeforeAddressQuery() {
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.list(member));
        assertThrows(MemberAccessRejectedException.class, () -> f.service.getItem(member, 1));
        assertThrows(IllegalArgumentException.class, () -> f.service.getItem(member, 0));
        assertEquals(0, f.queries);
    }
    @Test
    void publicGetRequiresOnlyMemberSessionAndReturnsAddressWithTrace() throws Exception {
        var f = new Fixture(); var mvc = mvc(f); var json = new ObjectMapper();
        var response = mvc.perform(get("/member/address/list").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsByteArray());
        assertEquals("学习收件人", body.path("data").get(0).path("name").asText());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        assertEquals(200, mvc.perform(get("/member/address/1").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse().getStatus());
        f.rows = List.of();
        var empty = mvc.perform(get("/member/address/list").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse();
        assertTrue(json.readTree(empty.getContentAsByteArray()).path("data").isEmpty());
    }
    @Test
    void httpRejectsAnonymousInvalidAndForeignRequestsAndHidesServerDetails() throws Exception {
        var f = new Fixture(); var mvc = mvc(f);
        assertEquals(401, mvc.perform(get("/member/address/list")).andReturn().getResponse().getStatus());
        for (String id : new String[]{"invalid", "0", "-1"}) {
            assertEquals(400, mvc.perform(get("/member/address/" + id).header("Authorization", "Bearer test-only-member"))
                    .andReturn().getResponse().getStatus());
        }
        f.rows = List.of(row(2, 9));
        assertEquals(404, mvc.perform(get("/member/address/2").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse().getStatus());
        f.broken = true;
        var response = mvc.perform(get("/member/address/list").header("Authorization", "Bearer test-only-member"))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus()); assertFalse(response.getContentAsString().contains("private-query-detail"));
    }
    @Test
    void xmlBindsMemberAndAddressAndFactoryCreatesProxyWithoutConnecting() throws Exception {
        var dataSource = new AbstractDataSource() {
            public Connection getConnection() { throw new AssertionError("must not connect"); }
            public Connection getConnection(String user, String password) { throw new AssertionError("must not connect"); }
        };
        var config = new Configuration(new Environment("offline", new JdbcTransactionFactory(), dataSource));
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberAddressMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input, config, "address", config.getSqlFragments()).parse();
        }
        String prefix = "com.yuan.mallportal.member.mapper.MemberAddressMapper.";
        var args = Map.of("memberId", 8L, "id", 1L);
        var detail = config.getMappedStatement(prefix + "selectOwned").getBoundSql(args);
        assertTrue(detail.getSql().contains("WHERE member_id = ? AND id = ?"));
        assertEquals(List.of("memberId", "id"), detail.getParameterMappings().stream().map(p -> p.getProperty()).toList());
        var list = config.getMappedStatement(prefix + "selectByMemberId").getBoundSql(args);
        assertTrue(list.getSql().contains("WHERE member_id = ?"));
        assertTrue(list.getSql().contains("ORDER BY default_status DESC, id ASC"));
        var factory = new CartWriteApiConfiguration().memberAddressMapper(new SqlSessionFactoryBuilder().build(config));
        factory.afterPropertiesSet(); assertInstanceOf(MemberAddressMapper.class, factory.getObject());
    }
    @Test
    void apiConfigurationRegistersReadChainAndPublicTracePatterns() {
        var imports = List.of(CartWriteApiConfiguration.class.getAnnotation(org.springframework.context.annotation.Import.class).value());
        assertTrue(imports.contains(MemberAddressService.class));
        assertTrue(imports.contains(PublicMemberAddressController.class));
        assertTrue(imports.contains(MemberAddressExceptionHandler.class));
        assertTrue(new CartWriteApiConfiguration().cartPublicTraceFilter().getUrlPatterns().contains("/member/address/*"));
        assertEquals(List.of("/internal/*"), List.copyOf(new CartWriteApiConfiguration()
                .cartInternalAccessFilter("unit_test_only_credential_1234567890", new ObjectMapper()).getUrlPatterns()));
    }
}
