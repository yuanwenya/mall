package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class MemberPasswordServiceTest {
    private static class Fixture implements MemberAccountMapper {
        public int insertAccount(String name, String hash) { throw new AssertionError("not used"); }
        final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        String hash = encoder.encode("old-password");
        long version = 2;
        int writes;
        boolean conflict;
        final MemberIdentity identity = new MemberIdentity(8, "learner", "member", 2);
        final MemberAccountService accounts = new MemberAccountService(this);
        final MemberCredentialService credentials = new MemberCredentialService(this, encoder);
        final MemberPasswordService service = new MemberPasswordService(accounts, credentials, this, encoder);
        public MemberAccount selectAccountById(long id) { return new MemberAccount(8, "learner", 1, 2500, version); }
        public MemberCredentials selectCredentialsByUsername(String name) { return new MemberCredentials(8, "learner", hash, 1, version); }
        public int changePasswordAndAdvanceVersion(long id, String nextHash, long expected) {
            writes++;
            if (conflict || expected != version) return 0;
            hash = nextHash;
            version++;
            return 1;
        }
    }

    @Test
    void updatesHashAndVersionAndRejectsOldIdentityAndOldPassword() {
        var f = new Fixture();
        assertEquals(3, f.service.changePassword(f.identity, "old-password", " new-password "));
        assertEquals(1, f.writes);
        assertNotEquals(" new-password ", f.hash);
        assertTrue(f.encoder.matches(" new-password ", f.hash));
        assertThrows(MemberAccessRejectedException.class, () -> f.accounts.requireActiveAccount(f.identity));
        assertThrows(MemberLoginRejectedException.class, () -> f.credentials.verify("learner", "old-password"));
        assertEquals(3, f.credentials.verify("learner", " new-password ").authVersion());
    }

    @Test
    void wrongOldPasswordDoesNotWrite() {
        var f = new Fixture();
        assertThrows(MemberLoginRejectedException.class, () -> f.service.changePassword(f.identity, "wrong", "new-password"));
        assertEquals(0, f.writes);
    }

    @Test
    void invalidNewPasswordDoesNotWrite() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.service.changePassword(f.identity, "old-password", " "));
        assertThrows(IllegalArgumentException.class, () -> f.service.changePassword(f.identity, "old-password", "密".repeat(25)));
        assertEquals(0, f.writes);
    }

    @Test
    void compareAndSetConflictDoesNotClaimSuccess() {
        var f = new Fixture();
        f.conflict = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.changePassword(f.identity, "old-password", "new-password"));
        assertEquals(2, f.version);
        assertTrue(f.encoder.matches("old-password", f.hash));
    }
}
