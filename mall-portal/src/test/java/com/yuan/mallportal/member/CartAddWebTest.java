package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.web.CartAddCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class CartAddWebTest {
    private static final String TEST_KEY = "unit_test_only_cart_add_key_1234567890";
    private static final String PATH = "/internal/member/cart/items";
    private final ObjectMapper json = new ObjectMapper();
    private final MemberIdentity identity = new MemberIdentity(8, "sample", "member", 2);

    private static class StubService extends CartAddService {
        int calls;
        RuntimeException failure;
        StubService() { super(null); }
        @Override
        public CartItem add(MemberIdentity identity, CartAddCommand command) {
            calls++;
            if (identity == null) throw new MemberAccessRejectedException();
            if (failure != null) throw failure;
            return new CartItem(201, identity.id(), command.skuId(), command.quantity(), 1, 0);
        }
    }

    private MockMvc mvc(StubService service) {
        return MockMvcBuilders.standaloneSetup(new CartAddController(service))
                .setControllerAdvice(new CartAddExceptionHandler())
                .addFilters(new MemberInternalAccessFilter(TEST_KEY, json)).build();
    }

    @Test
    void validRequestBindsInputAndReturnsCartWithTrace() throws Exception {
        var service = new StubService();
        var response = mvc(service).perform(post(PATH).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartAddInternalCommand(identity, 101L, 3))))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals(101, body.path("data").path("skuId").asLong());
        assertEquals(3, body.path("data").path("quantity").asInt());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        assertEquals(1, service.calls);
    }

    @Test
    void invalidValuesAndMalformedJsonStopBeforeService() throws Exception {
        var service = new StubService();
        for (String body : new String[]{"{}", "null", "{", "{\"skuId\":0,\"quantity\":3}",
                "{\"skuId\":101,\"quantity\":0}", "{\"skuId\":101,\"quantity\":1000}"}) {
            assertEquals(400, mvc(service).perform(post(PATH).header("X-Internal-Credential", TEST_KEY)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus());
        }
        assertEquals(0, service.calls);
    }

    @Test
    void missingInternalCredentialStopsBeforeService() throws Exception {
        var service = new StubService();
        assertEquals(403, mvc(service).perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartAddInternalCommand(identity, 101L, 3))))
                .andReturn().getResponse().getStatus());
        assertEquals(0, service.calls);
    }

    @Test
    void missingIdentityAndBusinessConflictHaveDistinctStatuses() throws Exception {
        var service = new StubService();
        assertEquals(401, mvc(service).perform(post(PATH).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartAddInternalCommand(null, 101L, 3))))
                .andReturn().getResponse().getStatus());
        service.failure = new CartConflictException();
        assertEquals(409, mvc(service).perform(post(PATH).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartAddInternalCommand(identity, 101L, 3))))
                .andReturn().getResponse().getStatus());
    }

    @Test
    void unexpectedFailureDoesNotExposeStorageDetails() throws Exception {
        var service = new StubService();
        service.failure = new IllegalStateException("private-storage-detail");
        var response = mvc(service).perform(post(PATH).header("X-Internal-Credential", TEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new CartAddInternalCommand(identity, 101L, 3))))
                .andReturn().getResponse();
        assertEquals(500, response.getStatus());
        assertFalse(response.getContentAsString().contains("private-storage-detail"));
    }
}
