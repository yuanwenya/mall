package com.yuan.mallportal.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;

class MemberInternalAccessFilterTest {
    private static final String TEST_CREDENTIAL = "unit_test_only_credential_1234567890";

    @Test
    void missingOrIncorrectCredentialStopsBeforeController() throws Exception {
        var filter = new MemberInternalAccessFilter(TEST_CREDENTIAL, new ObjectMapper());
        for (String supplied : new String[]{null, "wrong_value_with_valid_length_1234567890"}) {
            var request = new MockHttpServletRequest("POST", "/internal/member/accounts/verify");
            if (supplied != null) request.addHeader("X-Internal-Credential", supplied);
            var response = new MockHttpServletResponse();
            var chain = new MockFilterChain();
            filter.doFilter(request, response, chain);
            assertEquals(403, response.getStatus());
            assertNull(chain.getRequest());
            assertTrue(response.getHeader("X-Trace-Id").matches("[0-9a-f]{32}"));
        }
    }

    @Test
    void matchingCredentialContinuesAndPreservesValidTrace() throws Exception {
        var filter = new MemberInternalAccessFilter(TEST_CREDENTIAL, new ObjectMapper());
        var request = new MockHttpServletRequest("POST", "/internal/member/accounts/verify");
        request.addHeader("X-Internal-Credential", TEST_CREDENTIAL);
        request.addHeader("X-Trace-Id", "1234567890abcdef1234567890abcdef");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertSame(request, chain.getRequest());
        assertEquals("1234567890abcdef1234567890abcdef", response.getHeader("X-Trace-Id"));
    }

    @Test
    void refusesAnUnconfiguredInternalApi() {
        assertThrows(IllegalStateException.class, () -> new MemberInternalAccessFilter("", new ObjectMapper()));
    }
}
