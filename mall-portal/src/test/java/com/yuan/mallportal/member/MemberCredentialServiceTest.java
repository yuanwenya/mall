package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.MemberLoginRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberAccount;
import com.yuan.mallportal.member.model.MemberCredentials;
import com.yuan.mallportal.member.service.MemberCredentialService;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class MemberCredentialServiceTest {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private MemberAccountMapper mapper(Function<String, MemberCredentials> find) {
        return new MemberAccountMapper() {
            public int insertAccount(String name, String hash) { throw new AssertionError("not used"); }
            public int changePasswordAndAdvanceVersion(long id, String hash, long version) { throw new AssertionError("not used"); }
            public MemberCredentials selectCredentialsByUsername(String username) { return find.apply(username); }
            public MemberAccount selectAccountById(long id) { throw new AssertionError("not used"); }
        };
    }

    @Test
    void correctPasswordReturnsMemberIdentityWithoutIssuingToken() {
        var service = new MemberCredentialService(mapper(name ->
                new MemberCredentials(8, name, encoder.encode("test-password"), 1, 2)), encoder);
        var identity = service.verify("learner", "test-password");
        assertEquals(8, identity.id());
        assertEquals("member", identity.loginType());
        assertEquals(2, identity.authVersion());
    }

    @Test
    void absentWrongPasswordAndDisabledUseTheSameFailure() {
        var absent = new MemberCredentialService(mapper(name -> null), encoder);
        var wrong = new MemberCredentialService(mapper(name ->
                new MemberCredentials(8, name, encoder.encode("different"), 1, 0)), encoder);
        var disabled = new MemberCredentialService(mapper(name ->
                new MemberCredentials(8, name, encoder.encode("test-password"), 0, 0)), encoder);
        String message = assertThrows(MemberLoginRejectedException.class,
                () -> absent.verify("learner", "test-password")).getMessage();
        assertEquals(message, assertThrows(MemberLoginRejectedException.class,
                () -> wrong.verify("learner", "test-password")).getMessage());
        assertEquals(message, assertThrows(MemberLoginRejectedException.class,
                () -> disabled.verify("learner", "test-password")).getMessage());
    }

    @Test
    void trimsUsernameButPreservesPasswordWhitespace() {
        var service = new MemberCredentialService(mapper(name -> {
            assertEquals("learner", name);
            return new MemberCredentials(8, name, encoder.encode(" pass "), 1, 0);
        }), encoder);
        assertNotNull(service.verify(" learner ", " pass "));
        assertThrows(MemberLoginRejectedException.class, () -> service.verify("learner", "pass"));
    }

    @Test
    void invalidInputFailsBeforeQueryIncludingUtf8ByteLimit() {
        var service = new MemberCredentialService(mapper(name -> { throw new AssertionError("must not query"); }), encoder);
        assertThrows(MemberLoginRejectedException.class, () -> service.verify(null, "pass"));
        assertThrows(MemberLoginRejectedException.class, () -> service.verify(" ", "pass"));
        assertThrows(MemberLoginRejectedException.class, () -> service.verify("learner", " "));
        assertThrows(MemberLoginRejectedException.class, () -> service.verify("learner", "密".repeat(25)));
    }

    @Test
    void malformedStoredHashIsAServerDataError() {
        var service = new MemberCredentialService(mapper(name ->
                new MemberCredentials(8, name, "not-a-real-hash", 1, 0)), encoder);
        assertThrows(IllegalStateException.class, () -> service.verify("learner", "pass"));
    }

    @Test
    void missingAccountStillRunsPasswordMatching() {
        int[] calls = {0};
        PasswordEncoder tracking = new PasswordEncoder() {
            public String encode(CharSequence raw) { return encoder.encode(raw); }
            public boolean matches(CharSequence raw, String encoded) {
                calls[0]++;
                return encoder.matches(raw, encoded);
            }
        };
        var service = new MemberCredentialService(mapper(name -> null), tracking);
        assertThrows(MemberLoginRejectedException.class, () -> service.verify("missing", "pass"));
        assertEquals(1, calls[0]);
    }
}
