package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.CartWriteApiConfiguration;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartAddCommand;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class PublicCartAddWebTest {
    private static final String KEY = "unit_test_only_internal_key_1234567890";
    private static final String TOKEN = "Bearer unit-test-member-token";
    private final ObjectMapper json = new ObjectMapper();

    private static class Reader extends MemberSessionReader {
        RuntimeException failure;
        Reader() { super(new StpLogic("member")); }
        @Override public MemberIdentity current() {
            if (failure != null) throw failure;
            var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
            if (!TOKEN.equals(request.getHeader("Authorization"))) throw new MemberAccessRejectedException();
            return new MemberIdentity(8, "sample", "member", 2);
        }
    }

    private static class Cart extends CartAddService {
        int calls;
        RuntimeException failure;
        MemberIdentity received;
        Cart() { super(null); }
        @Override public CartItem add(MemberIdentity identity, CartAddCommand command) {
            calls++; received = identity;
            if (failure != null) throw failure;
            return new CartItem(201, identity.id(), command.skuId(), command.quantity(), 1, 0);
        }
    }

    private MockMvc mvc(Reader reader, Cart cart) {
        var config = new CartWriteApiConfiguration();
        var internal = config.cartInternalAccessFilter(KEY, json);
        var trace = config.cartPublicTraceFilter();
        return MockMvcBuilders.standaloneSetup(new PublicCartAddController(reader, cart), new CartAddController(cart))
                .setControllerAdvice(new PublicCartAddExceptionHandler(), new CartAddExceptionHandler())
                .addFilter(internal.getFilter(), internal.getUrlPatterns().toArray(String[]::new))
                .addFilter(trace.getFilter(), trace.getUrlPatterns().toArray(String[]::new)).build();
    }

    @Test
    void publicPostUsesSessionIdentityAndDoesNotNeedInternalCredential() throws Exception {
        var reader = new Reader(); var cart = new Cart();
        var response = mvc(reader, cart).perform(post("/cart/items").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"skuId\":101,\"quantity\":3,\"memberId\":999,\"identity\":{\"id\":999}}"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(8, body.path("data").path("memberId").asLong());
        assertEquals(8, cart.received.id());
        assertEquals(1, cart.calls);
        assertTrue(response.getHeader("X-Trace-Id").matches("[0-9a-f]{32}"));
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void missingOrWrongMemberTokenCannotReachCartService() throws Exception {
        var cart = new Cart(); var mvc = mvc(new Reader(), cart);
        for (String token : new String[]{"", "Bearer unit-test-admin-token"}) {
            var response = mvc.perform(post("/cart/items").header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"skuId\":101,\"quantity\":1}"))
                    .andReturn().getResponse();
            assertEquals(401, response.getStatus());
            assertEquals(response.getHeader("X-Trace-Id"), json.readTree(response.getContentAsString()).path("traceId").asText());
        }
        assertEquals(0, cart.calls);
    }

    @Test
    void malformedBodyCannotWriteAndGatewayTraceIsPreserved() throws Exception {
        var cart = new Cart(); String trace = "1234567890abcdef1234567890abcdef";
        for (String body : new String[]{"{}", "null", "{", "{\"skuId\":101,\"quantity\":0}"}) {
            var response = mvc(new Reader(), cart).perform(post("/cart/items").header("Authorization", TOKEN)
                    .header("X-Trace-Id", trace).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andReturn().getResponse();
            assertEquals(400, response.getStatus());
            assertEquals(trace, response.getHeader("X-Trace-Id"));
        }
        assertEquals(0, cart.calls);
    }

    @Test
    void internalPathStillRequiresItsCredential() throws Exception {
        var cart = new Cart();
        var response = mvc(new Reader(), cart).perform(post("/internal/member/cart/items")
                .header("Authorization", TOKEN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"skuId\":101,\"quantity\":1}"))
                .andReturn().getResponse();
        assertEquals(403, response.getStatus());
        assertEquals(0, cart.calls);
    }

    @Test
    void redisUnavailableFailsClosedWithoutWritingOrLeakingDetails() throws Exception {
        var reader = new Reader(); reader.failure = new RedisConnectionFailureException("private-redis-detail");
        var cart = new Cart();
        var response = mvc(reader, cart).perform(post("/cart/items").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"skuId\":101,\"quantity\":1}"))
                .andReturn().getResponse();
        assertEquals(503, response.getStatus());
        assertEquals(0, cart.calls);
        assertFalse(response.getContentAsString().contains("private-redis-detail"));
    }

    @Test
    void databaseIdentityRejectionAndBusinessConflictMapAfterSessionRead() throws Exception {
        var cart = new Cart();
        for (RuntimeException failure : new RuntimeException[]{new MemberAccessRejectedException(), new CartConflictException()}) {
            cart.failure = failure;
            var response = mvc(new Reader(), cart).perform(post("/cart/items").header("Authorization", TOKEN)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"skuId\":101,\"quantity\":1}"))
                    .andReturn().getResponse();
            assertEquals(failure instanceof MemberAccessRejectedException ? 401 : 409, response.getStatus());
        }
    }
}
