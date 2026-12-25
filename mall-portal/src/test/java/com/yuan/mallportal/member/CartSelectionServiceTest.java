package com.yuan.mallportal.member;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CartSelectionServiceTest {
    private final MemberIdentity identity = new MemberIdentity(8, "sample", "member", 2);
    private static class Fixture {
        List<CartItem> rows = List.of(new CartItem(1, 8, 101, 2, 1, 0));
        boolean stale;
        int reads;
        long memberId;
        final CartSelectionService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity input) {
                    if (stale || input == null) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1500, 2);
                }
            };
            service = new CartSelectionService(accounts, id -> { reads++; memberId = id; return rows; });
        }
    }

    @Test
    void readsOnlyVerifiedMemberAndReturnsSkuAndQuantity() {
        var f = new Fixture();
        var result = f.service.loadSelected(identity);
        assertEquals(8, f.memberId);
        assertEquals(List.of(new SkuSelection(101, 2)), result);
        assertThrows(UnsupportedOperationException.class, () -> result.clear());
    }

    @Test
    void staleAccountStopsBeforeReadingCart() {
        var f = new Fixture(); f.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> f.service.loadSelected(identity));
        assertEquals(0, f.reads);
    }

    @Test
    void emptySelectionIsNotAZeroAmountQuote() {
        var f = new Fixture(); f.rows = List.of();
        assertThrows(IllegalArgumentException.class, () -> f.service.loadSelected(identity));
    }

    @Test
    void overLimitRejectsRatherThanSilentlyQuotingTheFirstHundred() {
        var f = new Fixture();
        f.rows = IntStream.rangeClosed(1, 101).mapToObj(i -> new CartItem(i, 8, i, 1, 1, 0)).toList();
        assertThrows(IllegalArgumentException.class, () -> f.service.loadSelected(identity));
    }

    @Test
    void mismatchedOwnerUncheckedOrInvalidQuantityAreServerErrors() {
        for (var row : List.of(new CartItem(1, 9, 101, 1, 1, 0), new CartItem(1, 8, 101, 1, 0, 0),
                new CartItem(1, 8, 101, 1000, 1, 0))) {
            var f = new Fixture(); f.rows = List.of(row);
            assertThrows(IllegalStateException.class, () -> f.service.loadSelected(identity));
        }
    }

    @Test
    void nullOrDuplicateSkuResultsAreNotMergedSilently() {
        var f = new Fixture(); f.rows = null;
        assertThrows(IllegalStateException.class, () -> f.service.loadSelected(identity));
        f.rows = List.of(new CartItem(1, 8, 101, 1, 1, 0), new CartItem(2, 8, 101, 2, 1, 0));
        assertThrows(IllegalStateException.class, () -> f.service.loadSelected(identity));
    }

    @Test
    void realXmlBindsMemberAndFiltersCheckedWithOverflowSentinel() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberCartMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/MemberCartMapper.xml", config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCartMapper.selectChecked");
        String sql = statement.getBoundSql(Map.of("memberId", 8L)).getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("member_id = ? AND checked = 1"));
        assertTrue(sql.contains("ORDER BY id LIMIT 101"));
        assertEquals(6, statement.getResultMaps().get(0).getConstructorResultMappings().size());
        assertFalse(sql.contains("price"));
    }
}
