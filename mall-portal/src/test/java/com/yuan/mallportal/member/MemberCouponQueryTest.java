package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberCouponQueryMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.web.*;
import com.yuan.mallportal.pricing.MemberCoupon;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.*;

class MemberCouponQueryTest {
    private static final String TEST_KEY = "unit_test_only_credential_1234567890";
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity identity = new MemberIdentity(8, "sample", "member", 2);
    private final String path = "/internal/member/coupons/list";

    private static MemberCouponListItem item() {
        return new MemberCouponListItem(501, 10, "满50减10", MemberCoupon.State.AVAILABLE, "SKU",
                new BigDecimal("50.00"), new BigDecimal("10.00"), 1,
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));
    }

    private static class Fixture {
        long total = 1, memberId, countMemberId, offset;
        int limit, queryCalls;
        boolean stale, broken;
        List<MemberCouponListItem> rows = List.of(item());
        final MemberCouponQueryService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1500, 2);
                }
            };
            var mapper = new MemberCouponQueryMapper() {
                public long countOwned(long id) {
                    queryCalls++; countMemberId = id;
                    if (broken) throw new IllegalStateException("private-database-detail");
                    return total;
                }
                public List<MemberCouponListItem> selectOwnedPage(long id, long from, int size) {
                    queryCalls++; memberId = id; offset = from; limit = size; return rows;
                }
            };
            service = new MemberCouponQueryService(accounts, mapper);
        }
    }

    private MockMvc mvc(Fixture f) {
        return MockMvcBuilders.standaloneSetup(new MemberInternalCouponController(f.service))
                .setControllerAdvice(new MemberCouponQueryExceptionHandler())
                .addFilters(new MemberInternalAccessFilter(TEST_KEY, json)).build();
    }

    @Test
    void defaultsAndMemberOwnershipComeFromVerifiedAccount() {
        var f = new Fixture();
        var page = f.service.list(identity, null, null);
        assertEquals(1, page.pageNum()); assertEquals(20, page.pageSize());
        assertEquals(1, page.total()); assertEquals(8, f.countMemberId); assertEquals(8, f.memberId);
        assertEquals(0, f.offset); assertEquals(20, f.limit);
        assertEquals(501, page.items().get(0).memberCouponId());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
    }

    @Test
    void pageOffsetIsCalculatedWithoutIntOverflow() {
        var f = new Fixture();
        f.service.list(identity, 2, 2);
        assertEquals(2, f.offset); assertEquals(2, f.limit);
        f.service.list(identity, Integer.MAX_VALUE, 100);
        assertEquals(((long) Integer.MAX_VALUE - 1) * 100, f.offset);
    }

    @Test
    void invalidPaginationStopsBeforeQuerying() {
        var f = new Fixture();
        for (int[] input : new int[][]{{0, 20}, {1, 0}, {1, 101}}) {
            assertThrows(IllegalArgumentException.class, () -> f.service.list(identity, input[0], input[1]));
        }
        assertEquals(0, f.queryCalls);
    }

    @Test
    void staleAccountStopsBeforeCouponQueries() {
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.list(identity, 1, 20));
        assertEquals(0, f.queryCalls);
    }

    @Test
    void noCouponsIsAnEmptyPageRatherThanAQueryFailure() {
        var f = new Fixture(); f.total = 0; f.rows = List.of();
        var page = f.service.list(identity, 1, 20);
        assertEquals(0, page.total()); assertTrue(page.items().isEmpty());
    }

    @Test
    void invalidMapperResultsAreServerFailures() {
        var f = new Fixture(); f.rows = null;
        assertThrows(IllegalStateException.class, () -> f.service.list(identity, 1, 20));
        f.rows = List.of(item(), item());
        assertThrows(IllegalStateException.class, () -> f.service.list(identity, 1, 1));
    }

    @Test
    void internalHttpReturnsCouponSelectionFieldsAndTrace() throws Exception {
        var response = mvc(new Fixture()).perform(post(path).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new MemberCouponListCommand(identity, 1, 20))))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        var first = body.path("data").path("items").get(0);
        assertEquals(501, first.path("memberCouponId").asLong());
        assertEquals(10, first.path("discountAmount").asInt());
        assertEquals("AVAILABLE", first.path("state").asText());
        assertFalse(first.has("memberId"));
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void httpRejectsBadPaginationStaleAccountMissingCredentialAndStorageFailure() throws Exception {
        for (String mode : new String[]{"page", "stale", "credential", "broken"}) {
            var f = new Fixture(); f.stale = mode.equals("stale"); f.broken = mode.equals("broken");
            var request = post(path).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(new MemberCouponListCommand(identity, mode.equals("page") ? 0 : 1, 20)));
            if (!mode.equals("credential")) request.header("X-Internal-Credential", TEST_KEY);
            var response = mvc(f).perform(request).andReturn().getResponse();
            int expected = switch (mode) { case "page" -> 400; case "stale" -> 401; case "credential" -> 403; default -> 500; };
            assertEquals(expected, response.getStatus());
            assertFalse(response.getContentAsString().contains("private-database-detail"));
        }
    }

    @Test
    void realXmlBindsOwnershipPaginationAndTemplateJoin() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberCouponQueryMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/MemberCouponQueryMapper.xml", config.getSqlFragments()).parse();
        }
        var count = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCouponQueryMapper.countOwned");
        assertTrue(count.getBoundSql(Map.of("memberId", 8L)).getSql().contains("member_id = ?"));
        var page = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCouponQueryMapper.selectOwnedPage");
        var bound = page.getBoundSql(Map.of("memberId", 8L, "offset", 20L, "limit", 20));
        String sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("JOIN sms_coupon_template ct ON ct.id = mc.coupon_id"));
        assertTrue(sql.contains("WHERE mc.member_id = ?"));
        assertTrue(sql.contains("ORDER BY mc.id DESC LIMIT ? OFFSET ?"));
        assertEquals(3, bound.getParameterMappings().size());
        assertEquals(10, page.getResultMaps().get(0).getConstructorResultMappings().size());
    }
}
