package com.yuan.mallauth;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.service.MemberAccountVerifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberAccountVerifierTest {
    private MemberLoginCommand command() {
        var command = new MemberLoginCommand();
        command.setUsername(" learner ");
        command.setPassword(" pass ");
        return command;
    }

    @Test
    void returnsOnlyAValidMemberAndPreservesPasswordWhitespace() {
        var expected = new MemberPrincipal(8L, "learner", "member", 2L);
        var verifier = new MemberAccountVerifier(input -> {
            assertEquals("learner", input.getUsername());
            assertEquals(" pass ", input.getPassword());
            return new ApiResponse<>(200, "ok", expected);
        });
        var input = command();
        assertEquals(expected, verifier.verify(input));
        assertEquals(" learner ", input.getUsername());
    }

    @Test
    void rejectsInvalidInputBeforeRemoteCall() {
        var verifier = new MemberAccountVerifier(input -> { throw new AssertionError("must not call"); });
        assertThrows(LoginRejectedException.class, () -> verifier.verify(null));
        var input = command();
        input.setPassword("密".repeat(25));
        assertThrows(LoginRejectedException.class, () -> verifier.verify(input));
    }

    @Test
    void distinguishesCredentialRejectionFromUnavailableOrBrokenResponse() {
        assertThrows(LoginRejectedException.class,
                () -> new MemberAccountVerifier(input -> new ApiResponse<>(401, "no", null)).verify(command()));
        assertThrows(AuthUnavailableException.class,
                () -> new MemberAccountVerifier(input -> null).verify(command()));
        assertThrows(AuthUnavailableException.class,
                () -> new MemberAccountVerifier(input -> new ApiResponse<>(200, "ok", null)).verify(command()));
    }

    @Test
    void rejectsAdminAndInvalidIdentityFields() {
        var invalid = new MemberPrincipal[]{
            new MemberPrincipal(8L, "admin", "admin", 2L),
            new MemberPrincipal(null, "member", "member", 2L),
            new MemberPrincipal(8L, " ", "member", 2L),
            new MemberPrincipal(8L, "member", "member", -1L)};
        for (var principal : invalid) {
            assertThrows(AuthUnavailableException.class, () -> new MemberAccountVerifier(
                    input -> new ApiResponse<>(200, "ok", principal)).verify(command()));
        }
    }
}
