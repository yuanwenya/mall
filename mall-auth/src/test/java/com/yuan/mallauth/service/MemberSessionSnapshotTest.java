package com.yuan.mallauth.service;

import cn.dev33.satoken.exception.NotLoginException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberSessionSnapshotTest {
    @Test
    void mapsIntegerAndLongVersionsWithoutAcceptingClientLoginType() {
        var identity = SaTokenMemberSessionGateway.readSnapshot(8, "sample", 2L);
        assertEquals("member", identity.loginType());
        assertEquals(2L, identity.authVersion());
        assertEquals(identity, SaTokenMemberSessionGateway.readSnapshot(8, "sample", 2));
    }

    @Test
    void rejectsMissingNegativeOrFractionalSnapshotFields() {
        assertThrows(NotLoginException.class, () -> SaTokenMemberSessionGateway.readSnapshot(0, "sample", 2L));
        assertThrows(NotLoginException.class, () -> SaTokenMemberSessionGateway.readSnapshot(8, null, 2L));
        assertThrows(NotLoginException.class, () -> SaTokenMemberSessionGateway.readSnapshot(8, " ", 2L));
        for (Object version : new Object[]{-1L, "2", 2.5, new Object()}) {
            assertThrows(NotLoginException.class, () -> SaTokenMemberSessionGateway.readSnapshot(8, "sample", version));
        }
        assertThrows(NotLoginException.class, () -> SaTokenMemberSessionGateway.readSnapshot(8, "sample", null));
    }
}
