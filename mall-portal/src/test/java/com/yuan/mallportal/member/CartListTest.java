package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.PublicCartAddExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicCartListController;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** In-memory service/MVC checks and MyBatis parsing only; no database or Redis. */
class CartListTest {
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);

    private static class Fixture {
        List<CartItem> rows = List.of();
        boolean stale;
        int queries;
        long queriedMember;
        final CartListService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null || identity.id() != 8) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1000, 2);
                }
            };
            service = new CartListService(accounts, id -> { queries++; queriedMember = id; return rows; });
        }
    }

    private MockMvc mvc(Fixture f) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
                if (!"Bearer unit-test-member-token".equals(request.getHeader("Authorization"))) {
                    throw new MemberAccessRejectedException();
                }
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicCartListController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler())
                .addFilters(new CartTraceIdFilter()).build();
    }

    @Test
    void entireCartIncludesBothSelectedAndUnselectedRows() {
        var f = new Fixture();
        f.rows = List.of(new CartItem(201, 8, 101, 2, 1, 3), new CartItem(202, 8, 102, 1, 0, 0));
        assertEquals(f.rows, f.service.list(member));
        assertEquals(8, f.queriedMember);
    }

    @Test
    void foreignOrMissingQueryResultCannotBeReturned() {
        var f = new Fixture(); f.rows = List.of(new CartItem(201, 9, 101, 2, 1, 0));
        assertThrows(IllegalStateException.class, () -> f.service.list(member));
        f.rows = null;
        assertThrows(IllegalStateException.class, () -> f.service.list(member));
    }

    @Test
    void publicListIgnoresClientMemberIdAndReturnsTraceWithoutInternalCredential() throws Exception {
        var f = new Fixture(); f.rows = List.of(new CartItem(201, 8, 101, 2, 0, 3));
        var response = mvc(f).perform(get("/cart/list?memberId=999")
                .header("Authorization", "Bearer unit-test-member-token")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(8, body.path("data").get(0).path("memberId").asLong());
        assertEquals(0, body.path("data").get(0).path("checked").asInt());
        assertEquals(8, f.queriedMember);
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void emptyCartIsSuccessfulEmptyArray() throws Exception {
        var response = mvc(new Fixture()).perform(get("/cart/list")
                .header("Authorization", "Bearer unit-test-member-token")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        assertTrue(json.readTree(response.getContentAsString()).path("data").isArray());
        assertEquals(0, json.readTree(response.getContentAsString()).path("data").size());
    }

    @Test
    void missingLoginAndStaleDatabaseIdentityCannotQueryCart() throws Exception {
        var f = new Fixture();
        assertEquals(401, mvc(f).perform(get("/cart/list")).andReturn().getResponse().getStatus());
        f.stale = true;
        assertEquals(401, mvc(f).perform(get("/cart/list").header("Authorization", "Bearer unit-test-member-token"))
                .andReturn().getResponse().getStatus());
        assertEquals(0, f.queries);
    }

    @Test
    void actualXmlBindsMemberIdWithoutCheckedFilterOrTruncation() throws Exception {
        var config = new Configuration();
        String resource = "mapper/MemberCartListMapper.xml";
        try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        var bound = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCartListMapper.selectByMemberId")
                .getBoundSql(Map.of("memberId", 8L));
        String sql = bound.getSql().replaceAll("\\s+", " ").toLowerCase();
        assertTrue(sql.contains("where member_id = ?"));
        assertFalse(sql.contains("checked ="));
        assertFalse(sql.contains("limit"));
        assertEquals("memberId", bound.getParameterMappings().get(0).getProperty());
    }
}
