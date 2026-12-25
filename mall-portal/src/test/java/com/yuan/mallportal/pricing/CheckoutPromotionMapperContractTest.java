package com.yuan.mallportal.pricing;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutPromotionMapperContractTest {
    private Configuration mapping() throws Exception {
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/CheckoutPromotionMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/CheckoutPromotionMapper.xml", config.getSqlFragments()).parse();
        }
        return config;
    }

    @Test
    void bindsSkuScopeAndKeepsEnabledAndHalfOpenTimeWindow() throws Exception {
        var statement = mapping().getMappedStatement(
                "com.yuan.mallportal.mapper.CheckoutPromotionMapper.selectActiveBySkuIds");
        var bound = statement.getBoundSql(Map.of("skuIds", List.of(101L, 102L)));
        String sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("enabled = 1"));
        assertTrue(sql.contains("starts_at <= CURRENT_TIMESTAMP(3)"));
        assertTrue(sql.contains("ends_at > CURRENT_TIMESTAMP(3)"));
        assertEquals(2, bound.getParameterMappings().size());
        assertTrue(sql.contains("FROM sms_sku_promotion"));
        var mappings = statement.getResultMaps().get(0).getConstructorResultMappings();
        assertEquals(7, mappings.size());
        assertEquals(PromotionType.class, mappings.get(2).getJavaType());
        assertEquals(Integer.class, mappings.get(3).getJavaType());
    }

    @Test
    void emptyScopeDoesNotLoadEveryActivity() throws Exception {
        var bound = mapping().getMappedStatement(
                "com.yuan.mallportal.mapper.CheckoutPromotionMapper.selectActiveBySkuIds")
                .getBoundSql(Map.of("skuIds", List.of()));
        assertTrue(bound.getSql().contains("AND 1 = 0"));
        assertTrue(bound.getParameterMappings().isEmpty());
    }
}
