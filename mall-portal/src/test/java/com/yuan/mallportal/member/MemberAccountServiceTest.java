package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberAccount;
import com.yuan.mallportal.member.model.MemberCredentials;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.MemberAccountService;
import java.util.function.LongFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberAccountServiceTest {
    private final MemberIdentity identity = new MemberIdentity(8, "learner", "member", 2);

    private MemberAccountService service(LongFunction<MemberAccount> find) {
        return new MemberAccountService(new MemberAccountMapper() {
            public int insertAccount(String name, String hash) { throw new AssertionError("not used"); }
            public int changePasswordAndAdvanceVersion(long id, String hash, long version) { throw new AssertionError("not used"); }
            public MemberAccount selectAccountById(long id) { return find.apply(id); }
            public MemberCredentials selectCredentialsByUsername(String name) { throw new AssertionError("not used"); }
        });
    }

    @Test
    void readsFreshAccountWithoutRecheckingPassword() {
        var account = service(id -> new MemberAccount(id, "current-name", 1, 2500, 2))
                .requireActiveAccount(identity);
        assertEquals(2500, account.integrationPoints());
        assertEquals("current-name", account.username());
    }

    @Test
    void rejectsMissingDisabledAndVersionChangedAccounts() {
        assertThrows(MemberAccessRejectedException.class, () -> service(id -> null).requireActiveAccount(identity));
        assertThrows(MemberAccessRejectedException.class, () -> service(id -> new MemberAccount(id, "learner", 0, 0, 2))
                .requireActiveAccount(identity));
        assertThrows(MemberAccessRejectedException.class, () -> service(id -> new MemberAccount(id, "learner", 1, 0, 3))
                .requireActiveAccount(identity));
    }

    @Test
    void rejectsAdminOrInvalidIdentityBeforeQuery() {
        var service = service(id -> { throw new AssertionError("must not query"); });
        assertThrows(MemberAccessRejectedException.class, () -> service.requireActiveAccount(null));
        assertThrows(MemberAccessRejectedException.class,
                () -> service.requireActiveAccount(new MemberIdentity(8, "admin", "admin", 2)));
        assertThrows(MemberAccessRejectedException.class,
                () -> service.requireActiveAccount(new MemberIdentity(0, "learner", "member", 2)));
    }

    @Test
    void rejectsCorruptAccountDataAsServerFailure() {
        assertThrows(IllegalStateException.class, () -> service(id -> new MemberAccount(9, "learner", 1, 0, 2))
                .requireActiveAccount(identity));
        assertThrows(IllegalStateException.class, () -> service(id -> new MemberAccount(id, "learner", 1, -1, 2))
                .requireActiveAccount(identity));
    }
}
