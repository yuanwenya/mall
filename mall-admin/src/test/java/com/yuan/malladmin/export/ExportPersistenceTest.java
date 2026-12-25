package com.yuan.malladmin.export;
import com.yuan.malladmin.mapper.ExportDao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class ExportPersistenceTest {
 @TempDir Path root;
 static class Manager implements PlatformTransactionManager {
  boolean active;int commits,rollbacks;
  public TransactionStatus getTransaction(TransactionDefinition d){active=true;return new SimpleTransactionStatus();}
  public void commit(TransactionStatus s){commits++;active=false;}
  public void rollback(TransactionStatus s){rollbacks++;active=false;}
 }
 @Test void quotaCheckAndInsertShareShortTransaction(){var tx=new Manager();var calls=new ArrayList<String>();ExportDao dao=(ExportDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ExportDao.class},(o,m,a)->{assertTrue(tx.active);calls.add(m.getName());return switch(m.getName()){case "lockAdmission","insert"->1;case "liveCount","upperProductId"->0L;default->throw new AssertionError(m.getName());};});var store=new ExportJobStore(dao,ExportTestSupport.settings(root),tx);assertNotNull(store.create(1,"{}","a".repeat(32)));assertEquals(List.of("lockAdmission","liveCount","liveCount","upperProductId","insert"),calls);assertEquals(1,tx.commits);}
 @Test void quotaRejectsBeforeInsertAndRollsBack(){var tx=new Manager();var inserts=new AtomicInteger();ExportDao dao=(ExportDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ExportDao.class},(o,m,a)->switch(m.getName()){case "lockAdmission"->1;case "liveCount"->3L;case "insert"->{inserts.incrementAndGet();yield 1;}default->throw new AssertionError(m.getName());});var store=new ExportJobStore(dao,ExportTestSupport.settings(root),tx);assertEquals(429,assertThrows(ExportException.class,()->store.create(1,"{}","a".repeat(32))).status());assertEquals(0,inserts.get());assertEquals(1,tx.rollbacks);}
 @Test void insertFailureCannotCommitAdmissionOperation(){var tx=new Manager();ExportDao dao=(ExportDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ExportDao.class},(o,m,a)->switch(m.getName()){case "lockAdmission"->1;case "liveCount","upperProductId"->0L;case "insert"->throw new IllegalStateException("fake storage failure");default->throw new AssertionError(m.getName());});var store=new ExportJobStore(dao,ExportTestSupport.settings(root),tx);assertThrows(IllegalStateException.class,()->store.create(1,"{}","a".repeat(32)));assertEquals(1,tx.rollbacks);}
 @Test void nestedOuterTransactionIsRejected(){var store=new ExportJobStore(null,ExportTestSupport.settings(root),new Manager());TransactionSynchronizationManager.setActualTransactionActive(true);try{assertThrows(IllegalStateException.class,store::claim);}finally{TransactionSynchronizationManager.setActualTransactionActive(false);}}
 static Configuration mapping()throws Exception{var c=new Configuration();try(var input=ExportPersistenceTest.class.getClassLoader().getResourceAsStream("mapper/ExportDao.xml")){assertNotNull(input);new XMLMapperBuilder(input,c,"ExportDao.xml",c.getSqlFragments()).parse();}return c;}
 static String sql(Configuration c,String name,Map<String,Object> args){return c.getMappedStatement("com.yuan.malladmin.mapper.ExportDao."+name).getBoundSql(args).getSql().replaceAll("\\s+"," ");}
 @Test void leaseClaimAndSuccessFencesArePresent()throws Exception{var c=mapping();String claim=sql(c,"selectClaim",Map.of("maxAttempts",3));assertTrue(claim.contains("FOR UPDATE SKIP LOCKED"));assertTrue(claim.contains("lease_until<="));String complete=sql(c,"complete",Map.of());for(String required:List.of("token=?","state='RUNNING'","lease_until>","expires_at>","cancel_requested=0","deadline_at>"))assertTrue(complete.contains(required),required);assertEquals(19,c.getResultMap("com.yuan.malladmin.mapper.ExportDao.job").getConstructorResultMappings().size());}
 @Test void queryUsesBoundParametersKeysetAndBoundedStatement()throws Exception{var c=mapping();String attack="' OR 1=1 --";String page=sql(c,"page",Map.of("query",new ExportQuery(attack,null,null),"after",0L,"upper",100L,"limit",2));assertFalse(page.contains(attack));assertTrue(page.contains("id>? AND id<=?"));assertTrue(page.contains("ORDER BY id LIMIT ?"));assertEquals(5,c.getMappedStatement("com.yuan.malladmin.mapper.ExportDao.page").getTimeout());assertTrue(sql(c,"expireAndExhaust",Map.of("maxAttempts",3)).contains("LIMIT 50"));}
}
