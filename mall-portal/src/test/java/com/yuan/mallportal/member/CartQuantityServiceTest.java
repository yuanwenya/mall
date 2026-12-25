package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CartQuantityServiceTest {
    private final MemberIdentity identity = new MemberIdentity(8, "sample", "member", 2);
    private static class Fixture {
        long version, owner = 8;
        int quantity = 1, writes;
        boolean stale, revokeBeforeWrite;
        Integer forcedRows;
        final CartQuantityService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity input) {
                    if (stale || input == null) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1500, 2);
                }
            };
            service = new CartQuantityService(accounts, (id, member, authVersion, nextQuantity, expected) -> {
                writes++;
                if (forcedRows != null) return forcedRows;
                if (revokeBeforeWrite || id != 1 || member != owner || authVersion != 2 || expected != version) return 0;
                quantity = nextQuantity; version++; return 1;
            });
        }
    }

    @Test
    void successfulWriteReturnsNewVersionAndRequestedQuantity() {
        var f = new Fixture();
        assertEquals(new CartQuantityChange(1, 3, 1), f.service.change(identity, 1, 3, 0));
        assertEquals(3, f.quantity); assertEquals(1, f.version); assertEquals(1, f.writes);
    }

    @Test
    void secondUseOfOldVersionDoesNotOverwriteAcceptedChange() {
        var f = new Fixture(); f.service.change(identity, 1, 3, 0);
        assertThrows(CartConflictException.class, () -> f.service.change(identity, 1, 5, 0));
        assertEquals(3, f.quantity); assertEquals(1, f.version);
    }

    @Test
    void differentOwnerOrAccountRevocationBeforeWriteCannotBeReportedAsSuccess() {
        var other = new Fixture(); other.owner = 9;
        assertThrows(CartConflictException.class, () -> other.service.change(identity, 1, 3, 0));
        var revoked = new Fixture(); revoked.revokeBeforeWrite = true;
        assertThrows(CartConflictException.class, () -> revoked.service.change(identity, 1, 3, 0));
        assertEquals(1, other.quantity); assertEquals(1, revoked.quantity);
    }

    @Test
    void invalidQuantityVersionOrIdStopsBeforeWrite() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.service.change(identity, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> f.service.change(identity, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> f.service.change(identity, 1, 1000, 0));
        assertThrows(IllegalArgumentException.class, () -> f.service.change(identity, 1, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> f.service.change(identity, 1, 1, Long.MAX_VALUE));
        assertEquals(0, f.writes);
    }

    @Test
    void staleIdentityStopsBeforeCallingWriteMapper() {
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.change(identity, 1, 3, 0));
        assertEquals(0, f.writes);
    }

    @Test
    void unexpectedAffectedRowCountIsAServerFailure() {
        var f = new Fixture(); f.forcedRows = 2;
        assertThrows(IllegalStateException.class, () -> f.service.change(identity, 1, 3, 0));
    }

    @Test
    void realXmlBindsOwnershipCartVersionAndAccountStateInTheUpdate() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberCartWriteMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/MemberCartWriteMapper.xml", config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCartWriteMapper.updateQuantity");
        var bound = statement.getBoundSql(Map.of("cartItemId", 1L, "memberId", 8L, "authVersion", 2L,
                "quantity", 3, "expectedVersion", 0L));
        String sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("JOIN ums_member_account m ON m.id = c.member_id"));
        assertTrue(sql.contains("c.quantity = ?, c.version = c.version + 1"));
        assertTrue(sql.contains("c.id = ? AND c.member_id = ?"));
        assertTrue(sql.contains("c.version = ? AND c.version < 9223372036854775807"));
        assertTrue(sql.contains("m.status = 1 AND m.auth_version = ?"));
        assertEquals(5, bound.getParameterMappings().size());
    }
}
