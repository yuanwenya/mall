package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.CartProductMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.model.CartProductView.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Pure in-memory service, MVC and XML checks; no JDBC/Redis or application startup. */
class CartProductTest {
    private final MemberIdentity member = new MemberIdentity(8, "sample", "member", 2);
    private static class Fixture implements CartProductMapper {
        boolean missing, stale, wrongSku;
        int queries;
        final CartProductService service;
        Fixture() {
            var accounts = new MemberAccountService(null) {
                @Override public MemberAccount requireActiveAccount(MemberIdentity identity) {
                    if (stale || identity == null) throw new MemberAccessRejectedException();
                    return new MemberAccount(8, "sample", 1, 1000, 2);
                }
            };
            service = new CartProductService(accounts, this);
        }
        public ProductRow selectSellableProduct(long id) { queries++; return missing ? null : new ProductRow(id, "学习手机", 2); }
        public List<AttributeRow> selectSalesAttributes(long categoryId) {
            queries++; assertEquals(2, categoryId); return List.of(new AttributeRow(43, "颜色", 1, 1));
        }
        public List<OptionRow> selectSalesOptions(long categoryId) {
            queries++; return List.of(new OptionRow(43, "黑色"), new OptionRow(43, "蓝色"));
        }
        public List<Sku> selectEnabledSkus(long productId) {
            queries++;
            return List.of(new Sku(101, wrongSku ? 9 : productId, "A-BLACK", "{\"颜色\":\"黑色\"}",
                    new BigDecimal("749.00"), 25, 3, 22));
        }
    }
    private MockMvc mvc(Fixture f, boolean loggedIn) {
        var reader = new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {
                if (!loggedIn) throw new MemberAccessRejectedException();
                return member;
            }
        };
        return MockMvcBuilders.standaloneSetup(new PublicCartProductController(reader, f.service))
                .setControllerAdvice(new PublicCartAddExceptionHandler()).addFilters(new CartTraceIdFilter()).build();
    }
    @Test
    void assemblesAttributesAndExistingSkuChoicesWithoutCartWrites() {
        var f = new Fixture(); var result = f.service.getCartProduct(member, 1);
        assertEquals(1, result.id()); assertEquals(List.of("黑色", "蓝色"), result.productAttributeList().get(0).options());
        assertEquals(22, result.skuStockList().get(0).availableStock()); assertEquals(4, f.queries);
    }
    @Test
    void unavailableProductAndStaleIdentityStopQueriesEarly() {
        var f = new Fixture(); f.missing = true;
        assertThrows(CartProductUnavailableException.class, () -> f.service.getCartProduct(member, 1));
        assertEquals(1, f.queries);
        var stale = new Fixture(); stale.stale = true;
        assertThrows(MemberAccessRejectedException.class, () -> stale.service.getCartProduct(member, 1));
        assertEquals(0, stale.queries);
    }
    @Test
    void invalidIdAndForeignSkuCannotBecomeSelectionResults() {
        var f = new Fixture();
        assertThrows(IllegalArgumentException.class, () -> f.service.getCartProduct(member, 0));
        assertEquals(0, f.queries); f.wrongSku = true;
        assertThrows(IllegalStateException.class, () -> f.service.getCartProduct(member, 1));
    }
    @Test
    void httpHasProductIdPathTraceAndAuthenticationErrors() throws Exception {
        var f = new Fixture();
        var response = mvc(f, true).perform(get("/cart/getProduct/1")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        var body = new ObjectMapper().readTree(response.getContentAsString());
        assertEquals(101, body.path("data").path("skuStockList").get(0).path("id").asLong());
        assertEquals(response.getHeader("X-Trace-Id"), body.path("traceId").asText());
        assertEquals(401, mvc(new Fixture(), false).perform(get("/cart/getProduct/1")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc(f, true).perform(get("/cart/getProduct/bad")).andReturn().getResponse().getStatus());
        f.missing = true;
        assertEquals(404, mvc(f, true).perform(get("/cart/getProduct/1")).andReturn().getResponse().getStatus());
    }
    @Test
    void readTransactionDeclarationAndActualXmlMappingsAreValid() throws Exception {
        var transaction = CartProductService.class.getMethod("getCartProduct", MemberIdentity.class, long.class)
                .getAnnotation(Transactional.class);
        assertTrue(transaction.readOnly()); assertEquals(Isolation.REPEATABLE_READ, transaction.isolation());
        var config = new Configuration();
        try (var input = getClass().getClassLoader().getResourceAsStream("mapper/CartProductMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, "cart-product", config.getSqlFragments()).parse();
        }
        String prefix = "com.yuan.mallportal.member.mapper.CartProductMapper.";
        String productSql = config.getMappedStatement(prefix + "selectSellableProduct").getBoundSql(Map.of("productId", 1)).getSql();
        assertTrue(productSql.contains("publish_status = 1 AND delete_status = 0"));
        String attributes = config.getMappedStatement(prefix + "selectSalesAttributes").getBoundSql(Map.of("categoryId", 2)).getSql();
        assertTrue(attributes.contains("type = 0"));
        String sku = config.getMappedStatement(prefix + "selectEnabledSkus").getBoundSql(Map.of("productId", 1)).getSql();
        assertTrue(sku.contains("status = 1")); assertTrue(sku.contains("stock - lock_stock AS available_stock"));
    }
}
