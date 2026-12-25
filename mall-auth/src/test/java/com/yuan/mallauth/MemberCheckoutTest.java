package com.yuan.mallauth;

import cn.dev33.satoken.exception.NotLoginException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallauth.client.MemberCheckoutClient;
import com.yuan.mallauth.client.MemberCouponCheckoutClient;
import com.yuan.mallauth.client.MemberCartCheckoutClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.controller.MemberCheckoutController;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.service.*;
import feign.FeignException;
import feign.Request;
import feign.Response;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.*;

class MemberCheckoutTest {
    private final ObjectMapper json = new ObjectMapper();
    private final MemberPrincipal identity = new MemberPrincipal(8L, "sample", "member", 2L);
    private final MemberCheckoutCommand command = new MemberCheckoutCommand(
            List.of(new MemberCheckoutCommand.Item(101L, 1)), 500L);
    private final String path = "/auth/member/checkout/quote-without-coupon";

    private MemberCheckoutService service(MemberSessionGateway sessions, MemberCheckoutClient client) {
        return new MemberCheckoutService(sessions, client, input -> { throw new AssertionError("must not use coupon client"); }, forbiddenCartClient());
    }

    private MemberCartCheckoutClient forbiddenCartClient() {
        return new MemberCartCheckoutClient() {
            public ApiResponse<MemberCheckoutQuoteView> quoteWithoutCoupon(MemberInternalCartCheckoutCommand command) { throw new AssertionError(); }
            public ApiResponse<MemberCheckoutQuoteView> quoteWithCoupon(MemberInternalCartCouponCheckoutCommand command) { throw new AssertionError(); }
        };
    }

    private MemberSessionGateway sessions(MemberPrincipal principal) {
        return new MemberSessionGateway() {
            public MemberPrincipal currentSnapshot() {
                if (principal == null) throw expired();
                return principal;
            }
            public MemberLoginTokenView login(MemberPrincipal input) { throw new AssertionError(); }
            public void logout() { throw new AssertionError(); }
        };
    }

    private NotLoginException expired() {
        return NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN, "test", null);
    }

    private MemberCheckoutQuoteView quote() {
        var hundred = new BigDecimal("100.00"); var five = new BigDecimal("5.00");
        var ninetyFive = new BigDecimal("95.00"); var zero = new BigDecimal("0.00");
        var integration = new MemberCheckoutQuoteView.Integration(500, hundred, five, ninetyFive,
                List.of(new MemberCheckoutQuoteView.Share(101, hundred, five, ninetyFive)));
        return new MemberCheckoutQuoteView(
                new MemberCheckoutQuoteView.Promotion(List.of(new MemberCheckoutQuoteView.PromotionLine(
                        101, 1, hundred, hundred, zero, hundred, List.of())), hundred, zero, hundred),
                new MemberCheckoutQuoteView.Coupon(List.of(new MemberCheckoutQuoteView.CouponLine(
                        101, hundred, zero, hundred)), hundred, zero, hundred), integration,
                new MemberCheckoutQuoteView.Amount(integration, zero, ninetyFive), false);
    }

    private FeignException remote(int status) {
        var request = Request.create(Request.HttpMethod.POST, "http://unit.test/internal", Map.of(),
                new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("quote", Response.builder().request(request)
                .status(status).reason("test").headers(Map.of()).build());
    }

    private MemberCheckoutService couponService(MemberSessionGateway sessions, MemberCouponCheckoutClient client) {
        return new MemberCheckoutService(sessions,
                input -> { throw new AssertionError("must not fall back to no-coupon quote"); }, client, forbiddenCartClient());
    }

    private MemberCouponCheckoutCommand couponCommand() {
        return new MemberCouponCheckoutCommand(command.items(), command.requestedPoints(), 501L);
    }

    private MemberCheckoutQuoteView couponQuote() {
        var hundred = new BigDecimal("100.00"); var ten = new BigDecimal("10.00");
        var ninety = new BigDecimal("90.00"); var five = new BigDecimal("5.00");
        var eightyFive = new BigDecimal("85.00");
        var integration = new MemberCheckoutQuoteView.Integration(500, ninety, five, eightyFive,
                List.of(new MemberCheckoutQuoteView.Share(101, ninety, five, eightyFive)));
        return new MemberCheckoutQuoteView(quote().promotion(),
                new MemberCheckoutQuoteView.Coupon(List.of(new MemberCheckoutQuoteView.CouponLine(
                        101, hundred, ten, ninety)), hundred, ten, ninety), integration,
                new MemberCheckoutQuoteView.Amount(integration, new BigDecimal("6.00"), new BigDecimal("91.00")), true);
    }

    @Test
    void couponRequestCarriesServerIdentityAndSelectedClaimId() {
        var service = couponService(sessions(identity), input -> {
            assertEquals(identity, input.identity());
            assertEquals(501L, input.memberCouponId());
            assertEquals(command.items(), input.items());
            assertEquals(500L, input.requestedPoints());
            return new ApiResponse<>(200, "ok", couponQuote());
        });
        assertEquals(new BigDecimal("91.00"), service.quoteWithCoupon(couponCommand()).amount().payableAmount());
    }

    @Test
    void invalidClaimIdCannotSilentlyChooseTheNoCouponBranch() {
        var service = couponService(sessions(identity), input -> { throw new AssertionError(); });
        for (Long id : new Long[]{null, 0L, -1L}) {
            assertThrows(CheckoutRejectedException.class, () -> service.quoteWithCoupon(
                    new MemberCouponCheckoutCommand(command.items(), 0L, id)));
        }
        assertThrows(CheckoutRejectedException.class, () -> service.quoteWithCoupon(null));
    }

    @Test
    void invalidSessionCannotReachCouponClient() {
        for (var session : List.of(sessions(null), sessions(new MemberPrincipal(8L, "admin", "admin", 2L)))) {
            assertThrows(NotLoginException.class, () -> couponService(session,
                    input -> { throw new AssertionError(); }).quoteWithCoupon(couponCommand()));
        }
    }

    @Test
    void couponHttpAndBusinessFailuresUseTheSharedErrorMapping() {
        for (int status : new int[]{400, 401, 500}) {
            Class<? extends RuntimeException> type = status == 400 ? CheckoutRejectedException.class
                    : status == 401 ? NotLoginException.class : AuthUnavailableException.class;
            assertThrows(type, () -> couponService(sessions(identity), input -> { throw remote(status); })
                    .quoteWithCoupon(couponCommand()));
            assertThrows(type, () -> couponService(sessions(identity),
                    input -> new ApiResponse<>(status, "private-detail", null)).quoteWithCoupon(couponCommand()));
        }
    }

    @Test
    void couponRequestRejectsNoCouponSuccessfulResponse() {
        assertThrows(AuthUnavailableException.class, () -> couponService(sessions(identity),
                input -> new ApiResponse<>(200, "ok", quote())).quoteWithCoupon(couponCommand()));
    }

    @Test
    void publicCouponHttpReturnsTheTypedQuote() throws Exception {
        var service = couponService(sessions(identity), input -> new ApiResponse<>(200, "ok", couponQuote()));
        var response = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service))
                .setControllerAdvice(new AuthExceptionHandler()).build()
                .perform(post("/auth/member/checkout/quote-with-coupon").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(couponCommand()))).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var data = json.readTree(response.getContentAsString()).path("data");
        assertTrue(data.path("couponSelected").asBoolean());
        assertEquals(91, data.path("amount").path("payableAmount").asInt());
    }

    @Test
    void publicCouponDtoRequiresClaimIdAndValidNestedItems() throws Exception {
        var service = couponService(sessions(identity), input -> { throw new AssertionError(); });
        var mvc = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service))
                .setControllerAdvice(new AuthExceptionHandler()).build();
        for (String body : List.of(
                "{\"items\":[{\"skuId\":101,\"quantity\":1}],\"requestedPoints\":0}",
                "{\"items\":[{\"skuId\":101,\"quantity\":1}],\"requestedPoints\":0,\"memberCouponId\":0}",
                "{\"items\":[{\"skuId\":101,\"quantity\":0}],\"requestedPoints\":0,\"memberCouponId\":501}")) {
            var response = mvc.perform(post("/auth/member/checkout/quote-with-coupon")
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
            assertEquals(400, response.getStatus());
        }
    }

    @Test
    void constructsInternalIdentityFromSessionAndDoesNotLoginAgain() {
        var service = service(sessions(identity), input -> {
            assertEquals(identity, input.identity());
            assertEquals(command.items(), input.items());
            assertEquals(500L, input.requestedPoints());
            assertThrows(UnsupportedOperationException.class, () -> input.items().clear());
            return new ApiResponse<>(200, "ok", quote());
        });
        assertEquals(new BigDecimal("95.00"), service.quoteWithoutCoupon(command).amount().payableAmount());
    }

    @Test
    void extraPublicIdentityAndBalanceFieldsCannotReplaceServerInputs() throws Exception {
        var publicJson = "{\"items\":[{\"skuId\":101,\"quantity\":1}],\"requestedPoints\":500,"
                + "\"identity\":{\"id\":999},\"integrationPoints\":999999,\"price\":0.01}";
        var input = new ObjectMapper().disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .readValue(publicJson, MemberCheckoutCommand.class);
        var service = service(sessions(identity), internal -> {
            assertEquals(8L, internal.identity().id());
            assertEquals(2L, internal.identity().authVersion());
            return new ApiResponse<>(200, "ok", quote());
        });
        assertNotNull(service.quoteWithoutCoupon(input));
    }

    @Test
    void missingSessionOrAdminIdentityNeverReachesTheClient() {
        MemberCheckoutClient forbidden = input -> { throw new AssertionError("must not call"); };
        assertThrows(NotLoginException.class,
                () -> service(sessions(null), forbidden).quoteWithoutCoupon(command));
        assertThrows(NotLoginException.class, () -> service(sessions(
                new MemberPrincipal(8L, "admin", "admin", 2L)), forbidden).quoteWithoutCoupon(command));
    }

    @Test
    void malformedDirectServiceInputNeverReachesTheClient() {
        var service = service(sessions(identity), input -> { throw new AssertionError(); });
        assertThrows(CheckoutRejectedException.class, () -> service.quoteWithoutCoupon(null));
        assertThrows(CheckoutRejectedException.class, () -> service.quoteWithoutCoupon(
                new MemberCheckoutCommand(List.of(new MemberCheckoutCommand.Item(101L, 0)), 0L)));
    }

    @Test
    void mapsHttpAndBusinessRejectionsWithoutLeakingRemoteMessage() {
        for (int status : new int[]{400, 401, 403, 500}) {
            Class<? extends RuntimeException> type = status == 400 ? CheckoutRejectedException.class
                    : status == 401 ? NotLoginException.class : AuthUnavailableException.class;
            var http = service(sessions(identity), input -> { throw remote(status); });
            var body = service(sessions(identity),
                    input -> new ApiResponse<>(status, "private-remote-detail", null));
            assertThrows(type, () -> http.quoteWithoutCoupon(command));
            var error = assertThrows(type, () -> body.quoteWithoutCoupon(command));
            assertFalse(error.getMessage().contains("private-remote-detail"));
        }
    }

    @Test
    void refusesEmptyOrWrongBranchSuccessfulResponses() {
        var wrong = new MemberCheckoutQuoteView(quote().promotion(), quote().coupon(), quote().integration(), quote().amount(), true);
        for (var response : List.of(new ApiResponse<MemberCheckoutQuoteView>(200, "ok", null),
                new ApiResponse<>(200, "ok", wrong))) {
            assertThrows(AuthUnavailableException.class, () -> service(sessions(identity),
                    input -> response).quoteWithoutCoupon(command));
        }
    }

    @Test
    void responseContractKeepsLargeDecimalExact() throws Exception {
        var encoded = json.writeValueAsString(quote()).replace("95.00", "1111111111111111.11");
        var decoded = json.readValue(encoded, MemberCheckoutQuoteView.class);
        assertEquals(new BigDecimal("1111111111111111.11"), decoded.amount().payableAmount());
        assertEquals(new BigDecimal("1111111111111111.11"), decoded.integration().shares().get(0).payableAmount());
    }

    @Test
    void publicHttpReturnsTheFullTypedQuote() throws Exception {
        var service = service(sessions(identity), input -> new ApiResponse<>(200, "ok", quote()));
        var response = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service))
                .setControllerAdvice(new AuthExceptionHandler()).build()
                .perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(command)))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var data = json.readTree(response.getContentAsString()).path("data");
        assertEquals(95, data.path("amount").path("payableAmount").asInt());
        assertTrue(data.has("promotion")); assertFalse(data.has("identity"));
    }

    @Test
    void mvcValidatesNestedItemsAndMissingPointsBeforeCallingRemote() throws Exception {
        var service = service(sessions(identity), input -> { throw new AssertionError(); });
        var mvc = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service))
                .setControllerAdvice(new AuthExceptionHandler()).build();
        for (String input : List.of("{}", "{\"items\":[{\"skuId\":101,\"quantity\":0}],\"requestedPoints\":0}",
                "{\"items\":[null],\"requestedPoints\":0}", "{")) {
            var response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(input))
                    .andReturn().getResponse();
            assertEquals(400, response.getStatus());
            assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
        }
    }

    @Test
    void mvcMapsSessionAndRemoteFailuresTo401400Or503() throws Exception {
        var missingSessionService = service(sessions(null), input -> { throw new AssertionError(); });
        var missingSessionResponse = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(missingSessionService))
                .setControllerAdvice(new AuthExceptionHandler()).build()
                .perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(command)))
                .andReturn().getResponse();
        assertEquals(401, missingSessionResponse.getStatus());
        for (int status : new int[]{400, 401, 500}) {
            var service = service(sessions(identity), input -> { throw remote(status); });
            var response = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service))
                    .setControllerAdvice(new AuthExceptionHandler()).build()
                    .perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(command)))
                    .andReturn().getResponse();
            assertEquals(status == 500 ? 503 : status, response.getStatus());
        }
    }
}
