package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallportal.member.exception.MemberLoginRejectedException;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.model.MemberAccount;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.service.MemberCredentialService;
import com.yuan.mallportal.member.web.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.*;

class MemberInternalAccountWebTest {
    private static final String TEST_KEY = "unit_test_only_credential_1234567890";
    private final ObjectMapper json = new ObjectMapper();

    private MockMvc mvc(String mode) {
        var service = new MemberCredentialService(null, new BCryptPasswordEncoder(4)) {
            @Override
            public MemberIdentity verify(String username, String password) {
                if ("reject".equals(mode)) throw new MemberLoginRejectedException();
                if ("fail".equals(mode)) throw new IllegalStateException("private-server-details");
                return new MemberIdentity(8, "sample", "member", 2);
            }
        };
        var accounts = new MemberAccountService(null) {
            @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                if ("state-reject".equals(mode)) throw new MemberAccessRejectedException();
                return new MemberAccount(identity.id(), "current-name", 1, 2500, identity.authVersion());
            }
        };
        return MockMvcBuilders.standaloneSetup(new MemberInternalAccountController(service, accounts))
                .setControllerAdvice(new MemberInternalExceptionHandler())
                .addFilters(new MemberInternalAccessFilter(TEST_KEY, json)).build();
    }

    @Test
    void endpointReturnsTheAuthClientIdentityContractWithoutCredentials() throws Exception {
        var response = mvc("ok").perform(post("/internal/member/accounts/verify")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"sample\",\"password\":\"test-only\"}"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals("member", body.path("data").path("loginType").asText());
        assertEquals(2, body.path("data").path("authVersion").asLong());
        assertFalse(body.path("data").has("passwordHash"));
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
    }

    @Test
    void rejectsCredentialsAs401AndHidesServerFailureDetails() throws Exception {
        for (String mode : new String[]{"reject", "fail"}) {
            var response = mvc(mode).perform(post("/internal/member/accounts/verify")
                    .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"sample\",\"password\":\"test-only\"}"))
                    .andReturn().getResponse();
            assertEquals("reject".equals(mode) ? 401 : 500, response.getStatus());
            assertFalse(response.getContentAsString().contains("private-server-details"));
            assertTrue(json.readTree(response.getContentAsString()).path("data").isNull());
        }
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        var response = mvc("fail").perform(post("/internal/member/accounts/verify")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{")) .andReturn().getResponse();
        assertEquals(400, response.getStatus());
    }

    @Test
    void currentAccountReturnsFreshIdentityWithoutBalanceOrHash() throws Exception {
        var response = mvc("ok").perform(post("/internal/member/accounts/current")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":8,\"username\":\"old-name\",\"loginType\":\"member\",\"authVersion\":2}"))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = json.readTree(response.getContentAsString());
        assertEquals("current-name", body.path("data").path("username").asText());
        assertFalse(body.path("data").has("integrationPoints"));
        assertFalse(body.path("data").has("passwordHash"));
    }

    @Test
    void staleAccountStateReturns401() throws Exception {
        var response = mvc("state-reject").perform(post("/internal/member/accounts/current")
                .header("X-Internal-Credential", TEST_KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":8,\"username\":\"sample\",\"loginType\":\"member\",\"authVersion\":2}"))
                .andReturn().getResponse();
        assertEquals(401, response.getStatus());
    }
}
