package com.yuan.mallportal.pricing;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutSkuMapperContractTest {
    private Configuration mapping() throws Exception {
        var config = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("mapper/CheckoutSkuMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "mapper/CheckoutSkuMapper.xml", config.getSqlFragments()).parse();
        }
        return config;
    }

    @Test
    void parsesRecordMappingAndBindsSkuIdsAsParameters() throws Exception {
        var statement = mapping().getMappedStatement(
                "com.yuan.mallportal.mapper.CheckoutSkuMapper.selectSellableByIds");
        var bound = statement.getBoundSql(Map.of("skuIds", List.of(101L, 102L)));
        assertEquals(2, bound.getParameterMappings().size());
        assertFalse(bound.getSql().contains("101"));
        assertTrue(bound.getSql().contains("s.price AS unit_price"));
        assertEquals(3, statement.getResultMaps().get(0).getConstructorResultMappings().size());
    }

    @Test
    void emptyIdsCannotAccidentallyQueryEverySellableSku() throws Exception {
        var bound = mapping().getMappedStatement(
                "com.yuan.mallportal.mapper.CheckoutSkuMapper.selectSellableByIds")
                .getBoundSql(Map.of("skuIds", List.of()));
        assertTrue(bound.getSql().contains("AND 1 = 0"));
        assertTrue(bound.getParameterMappings().isEmpty());
    }
}
