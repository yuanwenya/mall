package com.yuan.mallauth;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.service.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberSessionServiceTest {
    private static class Sessions implements MemberSessionGateway {
        int logins;
        int logouts;
        MemberPrincipal identity;
        public MemberLoginTokenView login(MemberPrincipal principal) {
            logins++;
            identity = principal;
            return new MemberLoginTokenView("Authorization", "Bearer ", "unit-test-only-token", 60, principal);
        }
        public void logout() { logouts++; }
        public MemberPrincipal currentSnapshot() {
            if (identity == null) throw new AuthUnavailableException();
            return identity;
        }
    }
    private MemberSessionService sessionService(MemberAccountVerifier verifier, Sessions sessions) {
        return new MemberSessionService(verifier, sessions, new MemberAccountStateVerifier(
                snapshot -> new ApiResponse<>(200, "ok", snapshot)));
    }

    private MemberLoginCommand command() {
        var input = new MemberLoginCommand();
        input.setUsername("sample"); input.setPassword("test-only");
        return input;
    }

    @Test
    void verifiedIdentityReachesSessionGateway() {
        var principal = new MemberPrincipal(8L, "sample", "member", 2L);
        var sessions = new Sessions();
        var service = sessionService(new MemberAccountVerifier(
                input -> new ApiResponse<>(200, "ok", principal)), sessions);
        var result = service.login(command());
        assertEquals(principal, sessions.identity);
        assertEquals(1, sessions.logins);
        assertEquals(principal, result.principal());
    }

    @Test
    void rejectedCredentialsNeverCreateASession() {
        var sessions = new Sessions();
        var service = sessionService(new MemberAccountVerifier(
                input -> new ApiResponse<>(401, "no", null)), sessions);
        assertThrows(LoginRejectedException.class, () -> service.login(command()));
        assertEquals(0, sessions.logins);
    }

    @Test
    void wrongLoginTypeNeverCreatesAMemberSession() {
        var sessions = new Sessions();
        var service = sessionService(new MemberAccountVerifier(input -> new ApiResponse<>(200, "ok",
                new MemberPrincipal(8L, "admin", "admin", 2L))), sessions);
        assertThrows(AuthUnavailableException.class, () -> service.login(command()));
        assertEquals(0, sessions.logins);
    }

    @Test
    void logoutDelegatesToTheSessionGateway() {
        var sessions = new Sessions();
        sessionService(new MemberAccountVerifier(input -> null), sessions).logout();
        assertEquals(1, sessions.logouts);
    }

    @Test
    void currentSnapshotComesFromSessionWithoutVerifyingPasswordAgain() {
        var sessions = new Sessions();
        sessions.identity = new MemberPrincipal(8L, "sample", "member", 2L);
        var service = sessionService(new MemberAccountVerifier(
                input -> { throw new AssertionError("must not verify password"); }), sessions);
        assertEquals(sessions.identity, service.currentSnapshot());
        assertEquals(0, sessions.logins);
    }

    @Test
    void sessionSnapshotFailureIsNotReplacedWithAFakeIdentity() {
        var service = sessionService(new MemberAccountVerifier(input -> null), new Sessions());
        assertThrows(AuthUnavailableException.class, service::currentSnapshot);
    }

    @Test
    void currentRevalidatesSnapshotAndReturnsFreshAccountIdentity() {
        var sessions = new Sessions();
        sessions.identity = new MemberPrincipal(8L, "old-name", "member", 2L);
        var fresh = new MemberPrincipal(8L, "current-name", "member", 2L);
        var service = new MemberSessionService(new MemberAccountVerifier(
                input -> { throw new AssertionError("must not verify password"); }), sessions,
                new MemberAccountStateVerifier(input -> {
                    assertEquals(sessions.identity, input);
                    return new ApiResponse<>(200, "ok", fresh);
                }));
        assertEquals(fresh, service.current());
        assertEquals(0, sessions.logins);
    }

    @Test
    void invalidSessionStopsBeforeAccountStateCall() {
        var service = new MemberSessionService(new MemberAccountVerifier(input -> null), new Sessions(),
                new MemberAccountStateVerifier(input -> { throw new AssertionError("must not call"); }));
        assertThrows(AuthUnavailableException.class, service::current);
    }
}
