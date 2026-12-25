package com.yuan.mallportal.member;
import com.yuan.mallportal.member.model.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.executor.keygen.Jdbc3KeyGenerator;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Mapping contracts only; never opens a JDBC connection or executes DDL/DML. */
class OrderWriteMapperTest {
    Configuration config() throws Exception {
        var c=new Configuration();
        try(var input=getClass().getClassLoader().getResourceAsStream("mapper/OrderWriteMapper.xml")) {
            assertNotNull(input); new XMLMapperBuilder(input,c,"order-write",c.getSqlFragments()).parse();
        }
        return c;
    }
    @Test void orderInsertUsesGeneratedIdAndCopiesAddressValues() throws Exception {
        var c=config(); var statement=c.getMappedStatement("com.yuan.mallportal.member.mapper.OrderWriteMapper.insertOrder");
        assertInstanceOf(Jdbc3KeyGenerator.class,statement.getKeyGenerator());
        assertArrayEquals(new String[]{"row.id"},statement.getKeyProperties());
        var receiver=new MemberReceiveAddress(1,8,"name","phone",0,"","p","c","r","old street");
        var draft=new OrderDraft(8,"order1","key1","a".repeat(64),receiver,null,0,
                BigDecimal.TEN,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.TEN,LocalDateTime.of(2026,12,1,0,15));
        var row=new OrderInsert(draft); assertNull(row.getId());
        var bound=statement.getBoundSql(Map.of("row",row));
        assertTrue(bound.getParameterMappings().stream().anyMatch(p->p.getProperty().equals("row.draft.receiver.detailAddress")));
        row.setId(42L); assertEquals(42L,row.getId()); assertSame(draft,row.getDraft());
        // Setter check is not a real JDBC generated-key round trip.
    }
    @Test void batchUsesOneParentIdAndWholeLineAmounts() throws Exception {
        var item=new OrderItemDraft(1,101,"old name","code","{}",BigDecimal.TEN,2,
                new BigDecimal("20"),BigDecimal.ONE,BigDecimal.ONE,BigDecimal.ONE,new BigDecimal("17"));
        var statement=config().getMappedStatement("com.yuan.mallportal.member.mapper.OrderWriteMapper.insertItems");
        var bound=statement.getBoundSql(Map.of("orderId",42L,"items",List.of(item,item)));
        assertEquals(26,bound.getParameterMappings().size());
        assertEquals(2,bound.getParameterMappings().stream().filter(p->p.getProperty().equals("orderId")).count());
        assertTrue(bound.getSql().contains("product_name")); assertTrue(bound.getSql().contains("integration_amount"));
    }
}
