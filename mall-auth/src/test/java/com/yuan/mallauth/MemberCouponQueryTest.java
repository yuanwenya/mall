package com.yuan.mallauth;

import cn.dev33.satoken.exception.NotLoginException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.controller.MemberCouponController;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.service.*;
import feign.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.*;

class MemberCouponQueryTest {
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private final MemberPrincipal identity = new MemberPrincipal(8L, "sample", "member", 2L);
    private final String path = "/auth/member/coupons/list";
    private MemberSessionGateway sessions(MemberPrincipal principal) {
        return new MemberSessionGateway() {
            public MemberPrincipal currentSnapshot() {
                if (principal == null) throw NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN, "test", null);
                return principal;
            }
            public MemberLoginTokenView login(MemberPrincipal input) { throw new AssertionError(); }
            public void logout() { throw new AssertionError(); }
        };
    }
    private MemberCouponPageView page() {
        var item = new MemberCouponPageView.Item(501, 10, "coupon", "AVAILABLE", "SKU", new BigDecimal("50.00"),
                new BigDecimal("10.00"), 1, LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));
        return new MemberCouponPageView(List.of(item), 1L, 1, 20);
    }
    private FeignException remote(int code) {
        var request = Request.create(Request.HttpMethod.POST, "http://unit.test/internal", Map.of(),
                new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("list", Response.builder().request(request).status(code)
                .reason("test").headers(Map.of()).build());
    }

    @Test
    void defaultQueryUsesSessionIdentityAndCopiesReturnedItems() {
        var service = new MemberCouponQueryService(sessions(identity), input -> {
            assertEquals(identity, input.identity()); assertEquals(1, input.pageNum()); assertEquals(20, input.pageSize());
            return new ApiResponse<>(200, "ok", page());
        });
        var result = service.list(new MemberCouponListQuery(null, null));
        assertEquals(501, result.items().get(0).memberCouponId());
        assertThrows(UnsupportedOperationException.class, () -> result.items().clear());
    }

    @Test
    void invalidDirectQueryNeverCallsPortal() {
        var service = new MemberCouponQueryService(sessions(identity), input -> { throw new AssertionError(); });
        assertThrows(CouponQueryRejectedException.class, () -> service.list(null));
        for (var query : List.of(new MemberCouponListQuery(0, 20), new MemberCouponListQuery(1, 101))) {
            assertThrows(CouponQueryRejectedException.class, () -> service.list(query));
        }
    }

    @Test
    void missingOrWrongTypeSessionNeverCallsPortal() {
        for (var session : List.of(sessions(null), sessions(new MemberPrincipal(8L, "admin", "admin", 2L)))) {
            assertThrows(NotLoginException.class, () -> new MemberCouponQueryService(session,
                    input -> { throw new AssertionError(); }).list(new MemberCouponListQuery(1, 20)));
        }
    }

    @Test
    void mapsHttpAndBusiness400401AndServerErrors() {
        for (int status : new int[]{400, 401, 403, 500}) {
            Class<? extends RuntimeException> type = status == 400 ? CouponQueryRejectedException.class
                    : status == 401 ? NotLoginException.class : AuthUnavailableException.class;
            assertThrows(type, () -> new MemberCouponQueryService(sessions(identity), input -> { throw remote(status); })
                    .list(new MemberCouponListQuery(1, 20)));
            assertThrows(type, () -> new MemberCouponQueryService(sessions(identity),
                    input -> new ApiResponse<>(status, "private-detail", null)).list(new MemberCouponListQuery(1, 20)));
        }
    }

    @Test
    void rejectsMissingOrMismatchedRemotePage() {
        for (var response : List.of(new ApiResponse<MemberCouponPageView>(200, "ok", null),
                new ApiResponse<>(200, "ok", new MemberCouponPageView(page().items(), 1L, 9, 20)),
                new ApiResponse<>(200, "ok", new MemberCouponPageView(null, 1L, 1, 20)))) {
            assertThrows(AuthUnavailableException.class, () -> new MemberCouponQueryService(sessions(identity),
                    input -> response).list(new MemberCouponListQuery(1, 20)));
        }
    }

    @Test
    void publicHttpSupportsDefaultsAndRejectsInvalidPagination() throws Exception {
        var service = new MemberCouponQueryService(sessions(identity), input -> new ApiResponse<>(200, "ok", page()));
        var mvc = MockMvcBuilders.standaloneSetup(new MemberCouponController(service))
                .setControllerAdvice(new AuthExceptionHandler()).build();
        var response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var data = json.readTree(response.getContentAsString()).path("data");
        assertEquals(501, data.path("items").get(0).path("memberCouponId").asLong());
        assertFalse(data.path("items").get(0).has("memberId"));
        for (String body : List.of("{\"pageNum\":0}", "{\"pageSize\":101}", "{")) {
            assertEquals(400, mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andReturn().getResponse().getStatus());
        }
    }

    @Test
    void publicHttpMapsRemoteFailuresWithoutReturningPartialPage() throws Exception {
        for (int status : new int[]{400, 401, 500}) {
            var service = new MemberCouponQueryService(sessions(identity), input -> { throw remote(status); });
            var response = MockMvcBuilders.standaloneSetup(new MemberCouponController(service))
                    .setControllerAdvice(new AuthExceptionHandler()).build().perform(post(path)
                            .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse();
            assertEquals(status == 500 ? 503 : status, response.getStatus());
            assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
        }
    }

    @Test
    void typedContractPreservesDecimalAndUtcWallTime() throws Exception {
        String encoded = json.writeValueAsString(page()).replace("10.00", "1111111111111111.11");
        var decoded = json.readValue(encoded, MemberCouponPageView.class);
        assertEquals(new BigDecimal("1111111111111111.11"), decoded.items().get(0).discountAmount());
        assertEquals(page().items().get(0).startsAtUtc(), decoded.items().get(0).startsAtUtc());
    }
}
