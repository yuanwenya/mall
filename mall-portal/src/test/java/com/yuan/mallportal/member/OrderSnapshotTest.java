package com.yuan.mallportal.member;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.OrderSnapshotAssembler;
import com.yuan.mallportal.pricing.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import static org.junit.jupiter.api.Assertions.*;
class OrderSnapshotTest {
    BigDecimal n(String value) { return new BigDecimal(value); }
    List<OrderSkuSnapshot> metadata() {
        return List.of(new OrderSkuSnapshot(102,1,"old name","blue","{}",n("100")),
                new OrderSkuSnapshot(101,1,"old name","black","{}",n("100")));
    }
    CheckoutQuote quote() {
        var p=new PromotionPreviewResult(List.of(
                new PromotionResult(101,1,n("100"),n("100"),n("0"),n("100"),List.of()),
                new PromotionResult(102,1,n("100"),n("100"),n("0"),n("100"),List.of())),n("200"),n("0"),n("200"));
        var c=new CouponCheckoutResult(List.of(new CouponCheckoutLine(102,n("100"),n("10"),n("90")),
                new CouponCheckoutLine(101,n("100"),n("10"),n("90"))),n("200"),n("20"),n("180"));
        var i=new IntegrationPricingResult(1000,n("180"),n("10"),n("170"),List.of(
                new DiscountShare(102,n("90"),n("5"),n("85")),new DiscountShare(101,n("90"),n("5"),n("85"))));
        return new CheckoutQuote(p,c,i,new CheckoutAmountResult(i,n("5"),n("175")),true);
    }
    @Test void joinsByIdAndConservesWholeLineAmountsAndFreight() {
        var result=new OrderSnapshotAssembler().assemble(quote(),metadata());
        assertEquals(List.of(101L,102L),result.items().stream().map(OrderItemDraft::skuId).toList());
        assertEquals(n("175.00"),result.payAmount()); assertEquals(n("85.00"),result.items().get(0).payAmount());
        assertEquals("black",result.items().get(0).skuCode());
        assertThrows(UnsupportedOperationException.class,()->result.items().clear());
    }
    @Test void missingDuplicateAndChangedPriceMetadataAreRejected() {
        var a=new OrderSnapshotAssembler();
        assertThrows(IllegalStateException.class,()->a.assemble(quote(),List.of(metadata().get(0))));
        assertThrows(IllegalStateException.class,()->a.assemble(quote(),List.of(metadata().get(0),metadata().get(0))));
        var changed=List.of(metadata().get(0),new OrderSkuSnapshot(101,1,"name","black","{}",n("101")));
        assertThrows(IllegalStateException.class,()->a.assemble(quote(),changed));
    }
    @Test void incorrectTotalsAndSubCentAmountsAreNotRoundedIntoSuccess() {
        var q=quote(); var a=new OrderSnapshotAssembler();
        var wrong=new CheckoutQuote(q.promotion(),q.coupon(),q.integration(),new CheckoutAmountResult(q.integration(),n("5"),n("174")),true);
        assertThrows(IllegalStateException.class,()->a.assemble(wrong,metadata()));
        var fractional=List.of(metadata().get(0),new OrderSkuSnapshot(101,1,"name","black","{}",n("100.001")));
        assertThrows(IllegalStateException.class,()->a.assemble(q,fractional));
    }
    @Test void metadataXmlHasEmptyListGuardAndCorrectConstructorMapping() throws Exception {
        var c=new Configuration();
        try(var in=getClass().getClassLoader().getResourceAsStream("mapper/OrderSnapshotMapper.xml")) {
            assertNotNull(in); new XMLMapperBuilder(in,c,"snap",c.getSqlFragments()).parse();
        }
        var s=c.getMappedStatement("com.yuan.mallportal.member.mapper.OrderSnapshotMapper.selectSellable");
        assertTrue(s.getBoundSql(Map.of("skuIds",List.of())).getSql().contains("AND 1 = 0"));
        assertEquals(2,s.getBoundSql(Map.of("skuIds",List.of(101L,102L))).getParameterMappings().size());
    }
}
