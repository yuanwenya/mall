package com.yuan.mallauth;

import cn.dev33.satoken.exception.NotLoginException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallauth.client.MemberCartCheckoutClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.controller.MemberCheckoutController;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.service.*;
import feign.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.*;

class MemberCartCheckoutTest {
    private final ObjectMapper json = new ObjectMapper();
    private final MemberPrincipal identity = new MemberPrincipal(8L, "sample", "member", 2L);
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
    private MemberCheckoutService service(MemberPrincipal principal,
            Function<MemberInternalCartCheckoutCommand, ApiResponse<MemberCheckoutQuoteView>> without,
            Function<MemberInternalCartCouponCheckoutCommand, ApiResponse<MemberCheckoutQuoteView>> with) {
        var client = new MemberCartCheckoutClient() {
            public ApiResponse<MemberCheckoutQuoteView> quoteWithoutCoupon(MemberInternalCartCheckoutCommand command) { return without.apply(command); }
            public ApiResponse<MemberCheckoutQuoteView> quoteWithCoupon(MemberInternalCartCouponCheckoutCommand command) { return with.apply(command); }
        };
        return new MemberCheckoutService(sessions(principal), input -> { throw new AssertionError("manual items branch"); },
                input -> { throw new AssertionError("manual items branch"); }, client);
    }
    private MemberCheckoutQuoteView quote(boolean withCoupon) {
        var hundred = new BigDecimal("100.00"); var zero = new BigDecimal("0.00");
        var discount = new BigDecimal(withCoupon ? "10.00" : "0.00");
        var afterCoupon = hundred.subtract(discount);
        var points = new BigDecimal("5.00"); var afterPoints = afterCoupon.subtract(points);
        var freight = new BigDecimal(withCoupon ? "6.00" : "0.00");
        var integration = new MemberCheckoutQuoteView.Integration(500, afterCoupon, points, afterPoints,
                List.of(new MemberCheckoutQuoteView.Share(101, afterCoupon, points, afterPoints)));
        return new MemberCheckoutQuoteView(new MemberCheckoutQuoteView.Promotion(List.of(
                new MemberCheckoutQuoteView.PromotionLine(101, 1, hundred, hundred, zero, hundred, List.of())), hundred, zero, hundred),
                new MemberCheckoutQuoteView.Coupon(List.of(new MemberCheckoutQuoteView.CouponLine(101, hundred, discount, afterCoupon)),
                        hundred, discount, afterCoupon), integration,
                new MemberCheckoutQuoteView.Amount(integration, freight, afterPoints.add(freight)), withCoupon);
    }
    private FeignException remote(int status) {
        var request = Request.create(Request.HttpMethod.POST, "http://unit.test/internal", Map.of(), new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("cart", Response.builder().request(request).status(status).reason("test").headers(Map.of()).build());
    }

    @Test
    void withoutCouponUsesSessionIdentityAndSendsNoItems() {
        var service = service(identity, input -> {
            assertEquals(identity, input.identity()); assertEquals(500L, input.requestedPoints());
            assertFalse(json.valueToTree(input).has("items"));
            return new ApiResponse<>(200, "ok", quote(false));
        }, input -> { throw new AssertionError(); });
        assertEquals(new BigDecimal("95.00"), service.quoteCartWithoutCoupon(new MemberCartCheckoutCommand(500L)).amount().payableAmount());
    }

    @Test
    void withCouponSendsClaimIdAndServerIdentityWithoutItems() {
        var service = service(identity, input -> { throw new AssertionError(); }, input -> {
            assertEquals(identity, input.identity()); assertEquals(501L, input.memberCouponId());
            assertFalse(json.valueToTree(input).has("items"));
            return new ApiResponse<>(200, "ok", quote(true));
        });
        assertEquals(new BigDecimal("91.00"), service.quoteCartWithCoupon(new MemberCartCouponCheckoutCommand(500L, 501L)).amount().payableAmount());
    }

    @Test
    void invalidInputCannotChooseAnotherBranchOrReachPortal() {
        var service = service(identity, input -> { throw new AssertionError(); }, input -> { throw new AssertionError(); });
        assertThrows(CheckoutRejectedException.class, () -> service.quoteCartWithoutCoupon(new MemberCartCheckoutCommand(null)));
        assertThrows(CheckoutRejectedException.class, () -> service.quoteCartWithoutCoupon(null));
        assertThrows(CheckoutRejectedException.class, () -> service.quoteCartWithCoupon(new MemberCartCouponCheckoutCommand(0L, null)));
        assertThrows(CheckoutRejectedException.class, () -> service.quoteCartWithCoupon(new MemberCartCouponCheckoutCommand(-1L, 501L)));
    }

    @Test
    void invalidSessionCannotCallCartClients() {
        for (MemberPrincipal principal : new MemberPrincipal[]{null, new MemberPrincipal(8L, "admin", "admin", 2L)}) {
            assertThrows(NotLoginException.class, () -> service(principal, input -> { throw new AssertionError(); },
                    input -> { throw new AssertionError(); }).quoteCartWithoutCoupon(new MemberCartCheckoutCommand(0L)));
        }
    }

    @Test
    void cartFailuresReuseHttpAndBusinessMappings() {
        for (int status : new int[]{400, 401, 500}) {
            Class<? extends RuntimeException> type = status == 400 ? CheckoutRejectedException.class
                    : status == 401 ? NotLoginException.class : AuthUnavailableException.class;
            assertThrows(type, () -> service(identity, input -> { throw remote(status); }, input -> { throw new AssertionError(); })
                    .quoteCartWithoutCoupon(new MemberCartCheckoutCommand(0L)));
            assertThrows(type, () -> service(identity, input -> { throw new AssertionError(); },
                    input -> new ApiResponse<>(status, "private-detail", null))
                    .quoteCartWithCoupon(new MemberCartCouponCheckoutCommand(0L, 501L)));
        }
    }

    @Test
    void successfulResponseMustMatchCouponBranch() {
        assertThrows(AuthUnavailableException.class, () -> service(identity, input -> new ApiResponse<>(200, "ok", quote(true)),
                input -> { throw new AssertionError(); }).quoteCartWithoutCoupon(new MemberCartCheckoutCommand(0L)));
        assertThrows(AuthUnavailableException.class, () -> service(identity, input -> { throw new AssertionError(); },
                input -> new ApiResponse<>(200, "ok", quote(false))).quoteCartWithCoupon(new MemberCartCouponCheckoutCommand(0L, 501L)));
    }

    @Test
    void publicCartEndpointsAcceptPointsAndOptionalBranchSpecificClaim() throws Exception {
        var service = service(identity, input -> new ApiResponse<>(200, "ok", quote(false)), input -> new ApiResponse<>(200, "ok", quote(true)));
        var mvc = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service)).setControllerAdvice(new AuthExceptionHandler()).build();
        for (boolean withCoupon : new boolean[]{false, true}) {
            var body = withCoupon ? "{\"requestedPoints\":500,\"memberCouponId\":501}" : "{\"requestedPoints\":500}";
            var response = mvc.perform(post("/auth/member/checkout/cart/" + (withCoupon ? "quote-with-coupon" : "quote-without-coupon"))
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
            assertEquals(200, response.getStatus());
            assertEquals(withCoupon ? 91 : 95, json.readTree(response.getContentAsString()).path("data").path("amount").path("payableAmount").asInt());
        }
    }

    @Test
    void publicCartValidationRejectsMissingPointsOrMissingClaim() throws Exception {
        var service = service(identity, input -> { throw new AssertionError(); }, input -> { throw new AssertionError(); });
        var mvc = MockMvcBuilders.standaloneSetup(new MemberCheckoutController(service)).setControllerAdvice(new AuthExceptionHandler()).build();
        assertEquals(400, mvc.perform(post("/auth/member/checkout/cart/quote-without-coupon").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(post("/auth/member/checkout/cart/quote-with-coupon").contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedPoints\":0}")).andReturn().getResponse().getStatus());
    }
}
