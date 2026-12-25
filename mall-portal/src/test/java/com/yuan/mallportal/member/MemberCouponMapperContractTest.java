package com.yuan.mallportal.member;

import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberCouponMapperContractTest {
    private Configuration configuration() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/MemberCouponMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/MemberCouponMapper.xml", config.getSqlFragments()).parse();
        }
        return config;
    }

    @Test
    void claimQueryBindsBothClaimIdAndCurrentMemberId() throws Exception {
        var statement = configuration().getMappedStatement(
                "com.yuan.mallportal.member.mapper.MemberCouponMapper.selectOwnedCoupon");
        var bound = statement.getBoundSql(Map.of("id", 501L, "memberId", 8L));
        assertTrue(bound.getSql().contains("id = ? AND member_id = ?"));
        assertEquals(java.util.List.of("id", "memberId"), bound.getParameterMappings().stream()
                .map(org.apache.ibatis.mapping.ParameterMapping::getProperty).toList());
        assertEquals(4, statement.getResultMaps().get(0).getConstructorResultMappings().size());
    }

    @Test
    void templateAndScopeQueriesBindTemplateIdAndMapUtcFields() throws Exception {
        var config = configuration();
        var template = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCouponMapper.selectTemplate");
        assertEquals(7, template.getResultMaps().get(0).getConstructorResultMappings().size());
        assertTrue(template.getBoundSql(Map.of("couponId", 10L)).getSql().contains("id = ?"));
        var scope = config.getMappedStatement("com.yuan.mallportal.member.mapper.MemberCouponMapper.selectSkuIds");
        assertTrue(scope.getBoundSql(Map.of("couponId", 10L)).getSql().contains("coupon_id = ? ORDER BY sku_id"));
    }
}
