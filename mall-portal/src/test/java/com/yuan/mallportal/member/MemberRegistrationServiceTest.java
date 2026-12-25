package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class MemberRegistrationServiceTest {
    private static class Store implements MemberAccountMapper {
        MemberCredentials saved;
        int inserts;
        boolean failRead;
        public int insertAccount(String name, String hash) {
            inserts++;
            if (saved != null) throw new DuplicateKeyException("sample duplicate");
            saved = new MemberCredentials(8, name, hash, 1, 0);
            return 1;
        }
        public MemberCredentials selectCredentialsByUsername(String name) { return failRead ? null : saved; }
        public MemberAccount selectAccountById(long id) { throw new AssertionError("not used"); }
        public int changePasswordAndAdvanceVersion(long id, String hash, long version) { throw new AssertionError("not used"); }
    }

    @Test
    void createsHashAndIdentityAndCanVerifyTheExactPassword() {
        var store = new Store();
        var encoder = new BCryptPasswordEncoder(4);
        var identity = new MemberRegistrationService(store, encoder).register(" learner ", " pass ");
        assertEquals("learner", identity.username());
        assertEquals("member", identity.loginType());
        assertEquals(0, identity.authVersion());
        assertNotEquals(" pass ", store.saved.passwordHash());
        assertEquals(identity, new MemberCredentialService(store, encoder).verify("learner", " pass "));
    }

    @Test
    void duplicateDoesNotReplaceOriginalPassword() {
        var store = new Store();
        var encoder = new BCryptPasswordEncoder(4);
        var service = new MemberRegistrationService(store, encoder);
        service.register("learner", "first-password");
        String hash = store.saved.passwordHash();
        assertThrows(MemberRegistrationRejectedException.class, () -> service.register("learner", "second-password"));
        assertEquals(hash, store.saved.passwordHash());
    }

    @Test
    void invalidInputsFailBeforeInsert() {
        var store = new Store();
        var service = new MemberRegistrationService(store, new BCryptPasswordEncoder(4));
        assertThrows(IllegalArgumentException.class, () -> service.register(null, "password"));
        assertThrows(IllegalArgumentException.class, () -> service.register(" ", "password"));
        assertThrows(IllegalArgumentException.class, () -> service.register("learner", " "));
        assertThrows(IllegalArgumentException.class, () -> service.register("learner", "密".repeat(25)));
        assertEquals(0, store.inserts);
    }

    @Test
    void readFailureDoesNotReturnSuccessfulIdentity() {
        var store = new Store();
        store.failRead = true;
        var service = new MemberRegistrationService(store, new BCryptPasswordEncoder(4));
        assertThrows(IllegalStateException.class, () -> service.register("learner", "password"));
        // Plain-object unit test: transaction rollback must be verified separately against a database/proxy.
    }
}
