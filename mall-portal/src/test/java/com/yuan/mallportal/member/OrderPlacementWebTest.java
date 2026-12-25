package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.OrderPlacementExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicOrderPlacementController;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.model.OrderPlacementView;
import com.yuan.mallportal.member.service.OrderPlacementFacade;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.OrderPlacementCommand;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Standalone HTTP binding/advice checks with reader/facade substitutes; no application or resource connections. */
class OrderPlacementWebTest {
    private static final String PATH = "/order/generateOrder";
    private static final String BODY = "{\"requestKey\":\"request_123\",\"addressId\":7,\"memberCouponId\":null,\"requestedPoints\":0}";
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);

    private class Fixture {
        boolean loggedIn = true;
        RuntimeException failure;
        int calls;
        MemberIdentity capturedIdentity;
        OrderPlacementCommand capturedCommand;
        final OrderPlacementView result = new OrderPlacementView(42, "order_42", 0,
                new BigDecimal("175.00"), LocalDateTime.of(2026, 12, 2, 1, 15));
        final MockMvc mvc;
        Fixture() {
            var reader = new MemberSessionReader(new StpLogic("member")) {
                @Override public MemberIdentity current() {
                    if (!loggedIn) throw new MemberAccessRejectedException();
                    return member;
                }
            };
            var facade = new OrderPlacementFacade(null, null, null) {
                @Override public OrderPlacementView place(MemberIdentity identity, OrderPlacementCommand command) {
                    calls++; capturedIdentity = identity; capturedCommand = command;
                    if (failure != null) throw failure;
                    return result;
                }
            };
            mvc = MockMvcBuilders.standaloneSetup(new PublicOrderPlacementController(reader, facade))
                    .setControllerAdvice(new OrderPlacementExceptionHandler())
                    .addFilters(new CartTraceIdFilter()).build();
        }
    }

    @Test
    void validPublicRequestUsesSessionIdentityAndReturnsOrderAndTraceWithoutInternalHeader() throws Exception {
        var f = new Fixture();
        var response = f.mvc.perform(post(PATH).contentType("application/json").content(BODY))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus()); assertEquals(1, f.calls);
        assertEquals(member, f.capturedIdentity);
        assertEquals(new OrderPlacementCommand("request_123", 7L, null, 0L), f.capturedCommand);
        var body = json.readTree(response.getContentAsByteArray());
        assertEquals(200, body.path("code").asInt());
        assertEquals(42, body.path("data").path("orderId").asLong());
        assertEquals("order_42", body.path("data").path("orderSn").asText());
        assertEquals(0, body.path("data").path("status").asInt());
        assertEquals(0, new BigDecimal("175.00").compareTo(body.path("data").path("payAmount").decimalValue()));
        // Standalone MVC's configured JavaTime converter may render an ISO string or a component array.
        var expiry = body.path("data").path("expireAtUtc");
        if (expiry.isTextual()) {
            assertEquals(f.result.expireAtUtc(), LocalDateTime.parse(expiry.asText()));
        } else {
            assertTrue(expiry.isArray());
            assertEquals(2026, expiry.get(0).asInt()); assertEquals(12, expiry.get(1).asInt());
            assertEquals(2, expiry.get(2).asInt()); assertEquals(1, expiry.get(3).asInt());
            assertEquals(15, expiry.get(4).asInt());
        }
        assertTrue(response.getHeader("X-Trace-Id").matches("[0-9a-fA-F]{32}"));
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        assertFalse(body.path("data").has("requestHash"));
    }

    @Test
    void malformedOrInvalidInputIs400BeforeCallingFacade() throws Exception {
        var f = new Fixture();
        for (String body : List.of("{", "{}", "null",
                "{\"requestKey\":\"short\",\"addressId\":7,\"requestedPoints\":0}",
                "{\"requestKey\":\"bad key!\",\"addressId\":7,\"requestedPoints\":0}",
                "{\"requestKey\":\"request_123\",\"requestedPoints\":0}",
                "{\"requestKey\":\"request_123\",\"addressId\":0,\"requestedPoints\":0}",
                "{\"requestKey\":\"request_123\",\"addressId\":7,\"requestedPoints\":-1}",
                "{\"requestKey\":\"request_123\",\"addressId\":7,\"memberCouponId\":0,\"requestedPoints\":0}")) {
            assertEquals(400, f.mvc.perform(post(PATH).contentType("application/json").content(body))
                    .andReturn().getResponse().getStatus(), body);
        }
        assertEquals(0, f.calls);
    }

    @Test
    void missingMemberSessionIs401AndNeverCallsFacade() throws Exception {
        var f = new Fixture(); f.loggedIn = false;
        var response = f.mvc.perform(post(PATH).contentType("application/json").content(BODY))
                .andReturn().getResponse();
        assertEquals(401, response.getStatus()); assertEquals(0, f.calls);
        assertTrue(json.readTree(response.getContentAsByteArray()).path("data").isNull());
    }

    @Test
    void requestConflictAndStockFailureBecome409WithoutSuccessfulOrderData() throws Exception {
        for (RuntimeException failure : List.of(new OrderPlacementConflictException(), new OrderStockUnavailableException())) {
            var f = new Fixture(); f.failure = failure;
            var response = f.mvc.perform(post(PATH).contentType("application/json").content(BODY))
                    .andReturn().getResponse();
            assertEquals(409, response.getStatus());
            var body = json.readTree(response.getContentAsByteArray());
            assertEquals(409, body.path("code").asInt()); assertTrue(body.path("data").isNull());
            assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        }
    }

    @Test
    void missingOwnedAddressIs404() throws Exception {
        var f = new Fixture(); f.failure = new MemberAddressNotFoundException();
        var response = f.mvc.perform(post(PATH).contentType("application/json").content(BODY))
                .andReturn().getResponse();
        assertEquals(404, response.getStatus());
        assertTrue(json.readTree(response.getContentAsByteArray()).path("data").isNull());
    }

    @Test
    void dependencyFailuresAre503AndUnknownFailureIs500WithoutPrivateDetails() throws Exception {
        for (RuntimeException failure : List.of(new DataAccessResourceFailureException("private-storage-detail"),
                new QueryTimeoutException("private-query-detail"), new IllegalStateException("private-state-detail"))) {
            var f = new Fixture(); f.failure = failure;
            var response = f.mvc.perform(post(PATH).contentType("application/json").content(BODY))
                    .andReturn().getResponse();
            assertEquals(failure instanceof IllegalStateException ? 500 : 503, response.getStatus());
            assertFalse(response.getContentAsString().contains("private-"));
            assertTrue(json.readTree(response.getContentAsByteArray()).path("data").isNull());
        }
    }
}
