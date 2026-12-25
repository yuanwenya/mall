package com.yuan.mallauth;

import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberPrincipal;
import com.yuan.mallauth.exception.AuthUnavailableException;
import com.yuan.mallauth.service.MemberAccountStateVerifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberAccountStateVerifierTest {
    private final MemberPrincipal snapshot = new MemberPrincipal(8L, "old-name", "member", 2L);

    @Test
    void acceptsFreshNameForTheSameIdentityAndVersion() {
        var fresh = new MemberPrincipal(8L, "current-name", "member", 2L);
        assertEquals(fresh, new MemberAccountStateVerifier(input -> new ApiResponse<>(200, "ok", fresh)).verify(snapshot));
    }

    @Test
    void stateRejectionIsNotLoginAndNoIdentityIsReturned() {
        assertThrows(NotLoginException.class,
                () -> new MemberAccountStateVerifier(input -> new ApiResponse<>(401, "no", null)).verify(snapshot));
    }

    @Test
    void brokenOrMismatchedResponsesCannotReplaceTheMember() {
        assertThrows(AuthUnavailableException.class, () -> new MemberAccountStateVerifier(input -> null).verify(snapshot));
        assertThrows(AuthUnavailableException.class, () -> new MemberAccountStateVerifier(input ->
                new ApiResponse<>(200, "ok", new MemberPrincipal(9L, "other", "member", 2L))).verify(snapshot));
        assertThrows(AuthUnavailableException.class, () -> new MemberAccountStateVerifier(input ->
                new ApiResponse<>(200, "ok", new MemberPrincipal(8L, "sample", "member", 3L))).verify(snapshot));
    }
}
