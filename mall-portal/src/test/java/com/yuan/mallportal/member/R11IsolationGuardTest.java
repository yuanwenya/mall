package com.yuan.mallportal.member;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure identity guard checks; never constructs the opt-in test or opens JDBC. */
class R11IsolationGuardTest {
    @Test void rejectsBusinessSchemaAndPrivilegedUsersBeforeFixtureOperations() {
        assertThrows(IllegalStateException.class,
                () -> R11MySqlOptInTest.validateIdentity("mall_rebuild", "mall_r11_test@%"));
        assertThrows(IllegalStateException.class,
                () -> R11MySqlOptInTest.validateIdentity("mall_r11_verification", "root@localhost"));
        assertDoesNotThrow(
                () -> R11MySqlOptInTest.validateIdentity("mall_r11_verification", "mall_r11_test@%"));
    }
}
