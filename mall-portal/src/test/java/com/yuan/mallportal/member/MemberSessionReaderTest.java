package com.yuan.mallportal.member;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.session.MemberSessionReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MemberSessionReaderTest {
    private static class StubLogic extends StpLogic {
        boolean loggedIn = true, missingSession;
        int sessionReads;
        long id = 8;
        Object username = "sample", version = 2L;
        StubLogic() { super("member"); }
        @Override
        public void checkLogin() {
            if (!loggedIn) throw NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN,
                    "unit-test-only", null);
        }
        @Override public long getLoginIdAsLong() { return id; }
        @Override
        public SaSession getTokenSession(boolean create) {
            assertFalse(create, "reader must not create a missing session");
            sessionReads++;
            if (missingSession) return null;
            return new SaSession("unit-test-only-snapshot") {
                @Override public Object get(String key) {
                    return switch (key) {
                        case "username" -> username;
                        case "authVersion" -> version;
                        default -> null;
                    };
                }
            };
        }
    }

    @Test
    void readsServerSnapshotWithoutCreatingSessionAndAcceptsIntegerVersion() {
        var logic = new StubLogic();
        var reader = new MemberSessionReader(logic);
        assertEquals(new MemberIdentity(8, "sample", "member", 2), reader.current());
        logic.version = 2;
        assertEquals(2, reader.current().authVersion());
    }

    @Test
    void invalidLoginStopsBeforeSessionRead() {
        var logic = new StubLogic(); logic.loggedIn = false;
        assertThrows(MemberAccessRejectedException.class, () -> new MemberSessionReader(logic).current());
        assertEquals(0, logic.sessionReads);
    }

    @Test
    void missingSessionIsRejectedRatherThanCreated() {
        var logic = new StubLogic(); logic.missingSession = true;
        assertThrows(MemberAccessRejectedException.class, () -> new MemberSessionReader(logic).current());
    }

    @Test
    void malformedSnapshotCannotBecomeTrustedIdentity() {
        var logic = new StubLogic();
        var reader = new MemberSessionReader(logic);
        for (Object version : new Object[]{"2", 2.5, -1L}) {
            logic.version = version;
            assertThrows(MemberAccessRejectedException.class, reader::current);
        }
        logic.version = null;
        assertThrows(MemberAccessRejectedException.class, reader::current);
        logic.version = 2L; logic.username = " ";
        assertThrows(MemberAccessRejectedException.class, reader::current);
        logic.username = "sample"; logic.id = 0;
        assertThrows(MemberAccessRejectedException.class, reader::current);
    }

    @Test
    void adminLogicCannotBeInjectedAsMemberLogic() {
        assertThrows(IllegalArgumentException.class, () -> new MemberSessionReader(new StpLogic("admin")));
    }
}
