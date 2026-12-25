package com.yuan.malladmin;
import com.yuan.malladmin.service.OutboxWriter;import com.yuan.malladmin.mapper.OutboxMapper;import com.yuan.malladmin.model.OutboxEvent;
import com.yuan.malladmin.dto.ProductUpdateCommand;
import com.fasterxml.jackson.databind.ObjectMapper;import java.lang.reflect.Proxy;import java.util.*;
import org.junit.jupiter.api.Test;import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.*;import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;import org.springframework.transaction.support.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;import org.apache.ibatis.session.Configuration;
import static org.junit.jupiter.api.Assertions.*;
class ProductSearchOutboxTest {
 static class State implements SmartTransactionObject {boolean active,rollback;public boolean isRollbackOnly(){return rollback;}public void flush(){}}
 static class Fixture {
  final State state=new State();final List<OutboxEvent> rows=new ArrayList<>();String gate="OPEN";boolean failSecond;int version;
  final AbstractPlatformTransactionManager manager=new AbstractPlatformTransactionManager(){
   int old;protected Object doGetTransaction(){return state;}protected boolean isExistingTransaction(Object o){return state.active;}
   protected void doBegin(Object o,TransactionDefinition d){old=version;state.active=true;state.rollback=false;}
   protected void doCommit(DefaultTransactionStatus s){}protected void doRollback(DefaultTransactionStatus s){rows.clear();version=old;}
   protected void doSetRollbackOnly(DefaultTransactionStatus s){state.rollback=true;}
   protected void doCleanupAfterCompletion(Object o){state.active=false;state.rollback=false;}
  };
  final OutboxWriter writer;
  Fixture(){var mapper=(OutboxMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OutboxMapper.class},(o,m,a)->{
   if(m.getName().equals("searchWriteMode"))return gate;
   if(m.getName().equals("insert")){if(failSecond&&!rows.isEmpty())return 0;rows.add((OutboxEvent)a[0]);return 1;}
   throw new AssertionError(m.getName());});
   var advice=new TransactionInterceptor();advice.setTransactionManager(manager);advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());advice.afterPropertiesSet();
   var proxy=new ProxyFactory(new OutboxWriter(mapper,new ObjectMapper()));proxy.setProxyTargetClass(true);proxy.addAdvice(advice);writer=(OutboxWriter)proxy.getProxy();
  }
  void write(){new TransactionTemplate(manager).executeWithoutResult(s->{version++;writer.appendProductInvalidation(1L,version);});}
 }
 @Test void cacheAndSearchEventsShareBusinessTransaction()throws Exception{var f=new Fixture();f.write();assertEquals(2,f.rows.size());assertEquals("CACHE_INVALIDATE",f.rows.get(0).eventType());assertEquals("PRODUCT_CHANGED",f.rows.get(1).eventType());assertNotEquals(f.rows.get(0).eventId(),f.rows.get(1).eventId());assertEquals(1,f.rows.get(1).aggregateVersion());assertEquals(1,new ObjectMapper().readTree(f.rows.get(1).payload()).path("productId").asInt());}
 @Test void searchEventFailureRollsBackBusinessAndCacheEvent(){var f=new Fixture();f.failSecond=true;assertThrows(RuntimeException.class,f::write);assertEquals(0,f.version);assertTrue(f.rows.isEmpty());}
 @Test void maintenanceGateRejectsAndRollsBackWrites(){var f=new Fixture();f.gate="MAINTENANCE";assertThrows(RuntimeException.class,f::write);assertEquals(0,f.version);assertTrue(f.rows.isEmpty());}
 @Test void writerRequiresAnExistingTransaction(){var f=new Fixture();assertThrows(IllegalTransactionStateException.class,()->f.writer.appendProductInvalidation(1L,1));}
 @Test void brandOmissionPreservesWhileExplicitNullClears()throws Exception{
  var c=new Configuration();try(var in=getClass().getClassLoader().getResourceAsStream("mapper/ProductMapper.xml")){new XMLMapperBuilder(in,c,"products",c.getSqlFragments()).parse();}
  var command=new ProductUpdateCommand();command.setName("手机");command.setCategoryId(2L);command.setVersion(0L);
  var args=new HashMap<String,Object>();args.put("command",command);args.put("id",1L);args.put("minPrice",java.math.BigDecimal.ONE);
  var s=c.getMappedStatement("com.yuan.malladmin.mapper.ProductMapper.updateForEdit");assertFalse(s.getBoundSql(args).getSql().contains("brand_id ="));command.setBrandId(null);assertTrue(s.getBoundSql(args).getSql().contains("brand_id ="));
 }
}

