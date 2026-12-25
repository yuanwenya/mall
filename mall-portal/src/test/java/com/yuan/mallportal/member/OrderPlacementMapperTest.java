package com.yuan.mallportal.member;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.PlacedOrderRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SQL mapping contracts only; does not create a connection, start an application or execute SQL. */
class OrderPlacementMapperTest {
    private static final String PREFIX = "com.yuan.mallportal.member.mapper.OrderPlacementMapper.";

    private Configuration configuration() throws Exception {
        var config = new Configuration();
        for (String resource : List.of("mapper/MemberCartMapper.xml", "mapper/OrderPlacementMapper.xml")) {
            try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertNotNull(input);
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        return config;
    }

    private String normalized(BoundSql bound) { return bound.getSql().replaceAll("\\s+", " ").trim(); }

    private List<String> properties(BoundSql bound) {
        return bound.getParameterMappings().stream().map(mapping -> mapping.getProperty()).toList();
    }

    @Test
    void memberLockRequiresActiveAccountAndExactAuthenticationVersion() throws Exception {
        var bound = configuration().getMappedStatement(PREFIX + "lockMember")
                .getBoundSql(Map.of("memberId", 8L, "authVersion", 2L));
        assertTrue(normalized(bound).contains("WHERE id = ? AND status = 1 AND auth_version = ? FOR UPDATE"));
        assertEquals(List.of("memberId", "authVersion"), properties(bound));
    }

    @Test
    void persistedReplayIsScopedToMemberAndRequestKeyAndUsesCurrentRead() throws Exception {
        var config = configuration();
        var statement = config.getMappedStatement(PREFIX + "findByKey");
        var bound = statement.getBoundSql(Map.of("memberId", 8L, "requestKey", "request-1"));
        assertTrue(normalized(bound).contains("WHERE member_id = ? AND request_key = ? FOR UPDATE"));
        assertEquals(List.of("memberId", "requestKey"), properties(bound));
        assertEquals(PlacedOrderRow.class, statement.getResultMaps().get(0).getType());
        assertEquals(List.of("id", "member_id", "order_sn", "request_hash", "status", "pay_amount", "expire_at"),
                statement.getResultMaps().get(0).getConstructorResultMappings().stream()
                        .map(mapping -> mapping.getColumn()).toList());
    }

    @Test
    void selectedCartReadLocksOnlyOwnCheckedActiveRowsAndRetainsOverflowSentinel() throws Exception {
        var statement = configuration().getMappedStatement(PREFIX + "lockCheckedCart");
        var bound = statement.getBoundSql(Map.of("memberId", 8L));
        assertTrue(normalized(bound).contains("WHERE member_id = ? AND checked = 1 AND delete_status = 0 ORDER BY id LIMIT 101 FOR UPDATE"));
        assertEquals(List.of("memberId"), properties(bound));
        assertEquals(CartItem.class, statement.getResultMaps().get(0).getType());
        assertEquals("com.yuan.mallportal.member.mapper.MemberCartMapper.cartItem", statement.getResultMaps().get(0).getId());
    }

    @Test
    void cartConsumptionRequiresOwnershipVersionAndUnconsumedSelection() throws Exception {
        var bound = configuration().getMappedStatement(PREFIX + "deleteCartRow")
                .getBoundSql(Map.of("memberId", 8L, "id", 201L, "version", 3L));
        assertEquals(List.of("memberId", "id", "version"), properties(bound));
        assertTrue(normalized(bound).contains("SET delete_status = 1 WHERE member_id = ? AND id = ? AND version = ? AND checked = 1 AND delete_status = 0"));
    }

    @Test
    void timeoutOutboxIsOwnedByPortalAndImmediatelyAvailableForTtlDispatch() throws Exception {
        var now = LocalDateTime.of(2026, 12, 2, 0, 0);
        var bound = configuration().getMappedStatement(PREFIX + "insertTimeout").getBoundSql(Map.of(
                "orderId", 42L, "eventId", "event-42", "nowUtc", now));
        var sql = normalized(bound);
        assertTrue(sql.contains("'mall-portal', 'ORDER', ?, 0, 'ORDER_TIMEOUT'"));
        assertTrue(sql.contains("JSON_OBJECT('orderId', ?), 'NEW', 0, ?, ?, ?"));
        assertEquals(List.of("eventId", "orderId", "orderId", "nowUtc", "nowUtc", "nowUtc", "requestTrace"), properties(bound));
        assertTrue(bound.hasAdditionalParameter("requestTrace"));
    }
}
