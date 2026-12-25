package com.yuan.mallportal.member;

import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.messaging.*;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import static org.junit.jupiter.api.Assertions.*;

/**
 * NOT part of the agent's offline test whitelist. Explicit opt-in only, localhost only,
 * fixed dedicated schema/user, scoped fixture row cleanup. No RabbitMQ or Redis connection.
 */
@EnabledIfEnvironmentVariable(named="R11_MYSQL_OPT_IN",matches="RUN_ISOLATED_R11_MYSQL_TESTS")
class R11MySqlOptInTest {
 static final long ORDER=811000042L,MEMBER=811000008L,SKU=811000101L,COUPON=811000501L;
 static final String CATALOG="mall_r11_verification",USER="mall_r11_test";
 JdbcTemplate jdbc;DataSource dataSource;Clock clock;
 static void validateIdentity(String catalog,String currentUser){
  if(!CATALOG.equals(catalog)||currentUser==null||!currentUser.startsWith(USER+"@"))
   throw new IllegalStateException("R11 requires the dedicated verification database and user");
 }
 @BeforeEach void setUp()throws Exception{
  // Read credentials only after JUnit's class-level opt-in condition has been satisfied.
  int port=Integer.parseInt(System.getenv().getOrDefault("R11_TEST_MYSQL_PORT","3307"));
  if(port<1||port>65535)throw new IllegalArgumentException("Invalid isolated MySQL port");
  String password=System.getenv("R11_TEST_DB_PASSWORD");
  if(password==null||password.isBlank())throw new IllegalStateException("Missing isolated test password");
  var ds=new DriverManagerDataSource();
  ds.setUrl("jdbc:mysql://127.0.0.1:"+port+"/"+CATALOG+"?serverTimezone=UTC&connectTimeout=3000&socketTimeout=15000&useSSL=false&allowPublicKeyRetrieval=true");
  ds.setUsername(USER);ds.setPassword(password);dataSource=ds;jdbc=new JdbcTemplate(ds);
  try(Connection connection=ds.getConnection()){
   validateIdentity(connection.getCatalog(),jdbc.queryForObject("SELECT CURRENT_USER()",String.class));
   if(!connection.getMetaData().getDatabaseProductVersion().startsWith("8."))throw new IllegalStateException("Requires MySQL 8");
  }
  new ResourceDatabasePopulator(new ClassPathResource("r11-fixture.sql")).execute(ds);
  // Only after the isolated database/user guard above; keep the opt-in fixture compatible with V018 metadata.
  if(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=? AND table_name='outbox_event' AND column_name='trace_id'",Integer.class,CATALOG)==0)
   jdbc.execute("ALTER TABLE outbox_event ADD COLUMN trace_id CHAR(32) NULL");
  Integer engines=jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=? AND engine<>'InnoDB'",Integer.class,CATALOG);
  if(engines==null||engines!=0)throw new IllegalStateException("Verification tables must use InnoDB");
  Integer others=jdbc.queryForObject("SELECT COUNT(*) FROM oms_order WHERE id<>?",Integer.class,ORDER);
  if(others==null||others!=0)throw new IllegalStateException("Dedicated schema contains non-fixture orders; refusing cleanup");
  jdbc.update("DELETE FROM inbox_event WHERE event_id='r11_mysql_event'");
  jdbc.update("DELETE FROM inbox_failure WHERE LOCATE('r11_mysql_event',raw_body)>0");
  jdbc.update("DELETE FROM payment_refund_task WHERE order_id=?",ORDER);
  jdbc.update("DELETE FROM payment_notification WHERE order_id=?",ORDER);
  jdbc.update("DELETE FROM outbox_event WHERE producer='mall-portal' AND aggregate_id=?",ORDER);
  jdbc.update("DELETE FROM oms_order_integration_hold WHERE order_id=?",ORDER);
  jdbc.update("DELETE FROM oms_order_item WHERE order_id=?",ORDER);
  jdbc.update("DELETE FROM oms_order WHERE id=?",ORDER);
  jdbc.update("DELETE FROM sms_member_coupon WHERE id=?",COUPON);
  jdbc.update("DELETE FROM pms_sku_stock WHERE id=?",SKU);
  jdbc.update("DELETE FROM ums_member_account WHERE id=?",MEMBER);
  clock=Clock.fixed(Instant.now(),ZoneOffset.UTC);var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);
  jdbc.update("INSERT INTO ums_member_account VALUES(?,1,1000,100,2)",MEMBER);
  jdbc.update("INSERT INTO pms_sku_stock VALUES(?,10,2,0)",SKU);
  jdbc.update("INSERT INTO oms_order(id,member_id,order_sn,status,pay_amount,member_coupon_id,used_points,expire_at) VALUES(?,?,'r11_mysql_order',0,100,?,100,?)",ORDER,MEMBER,COUPON,now.minusMinutes(1));
  jdbc.update("INSERT INTO oms_order_item VALUES(1,?,?,2)",ORDER,SKU);
  jdbc.update("INSERT INTO sms_member_coupon VALUES(?,?,'HELD',?)",COUPON,MEMBER,ORDER);
  jdbc.update("INSERT INTO oms_order_integration_hold VALUES(?,?,100,'HELD')",ORDER,MEMBER);
 }
 class Actor {
  final DataSourceTransactionManager manager=new DataSourceTransactionManager(dataSource);
  final OrderLifecycleMapper mapper;final MessagingDao messages;final OrderCancelTxService cancel;final OrderPaymentTxService pay;final InboxTxService inbox;final OrderExpiryService scan;
  final OutboxClaimService claims;final MessageFailureTxService failures;
  Runnable selected=()->{};String fail="";
  @SuppressWarnings("unchecked") <T>T proxy(T target){var advice=new TransactionInterceptor();advice.setTransactionManager(manager);advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());advice.afterPropertiesSet();var p=new ProxyFactory(target);p.setProxyTargetClass(true);p.addAdvice(advice);return (T)p.getProxy();}
  Actor(String name)throws Exception{
   var cfg=new org.apache.ibatis.session.Configuration();
   cfg.setEnvironment(new Environment(name,new SpringManagedTransactionFactory(),dataSource));cfg.setDefaultStatementTimeout(5);
   for(String file:List.of("mapper/OrderLifecycleMapper.xml","mapper/MessagingDao.xml")){
    try(var in=getClass().getClassLoader().getResourceAsStream(file)){new XMLMapperBuilder(in,cfg,file,cfg.getSqlFragments()).parse();}
   }
   var session=new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(cfg));
   var raw=session.getMapper(OrderLifecycleMapper.class);
   mapper=(OrderLifecycleMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->{
    if(m.getName().equals(fail))return 0;
    try{Object result=m.invoke(raw,a);if(m.getName().equals("expiredPage")&&!((List<?>)result).isEmpty())selected.run();return result;}
    catch(InvocationTargetException e){throw e.getCause();}
   });
   var resources=proxy(new OrderResourcesService(mapper));
   cancel=proxy(new OrderCancelTxService(mapper,resources,new MemberAccountService(null),clock));
   pay=proxy(new OrderPaymentTxService(mapper,resources,clock));
   messages=session.getMapper(MessagingDao.class);
   inbox=proxy(new InboxTxService(messages,new EventCodec(new ObjectMapper()),cancel,mapper,clock));
   claims=proxy(new OutboxClaimService(messages,clock));failures=proxy(new MessageFailureTxService(messages,clock));
   scan=new OrderExpiryService(mapper,cancel,clock,new ExpiryScanSettings(20,2,name));
  }
 }
 PaymentFact fact(){return new PaymentFact("r11_mysql_pay_event","r11_mysql_payment","r11_mysql_order","mall_learning","CNY",new BigDecimal("100.00"),LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC));}
 OrderEvent event(){var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);return new OrderEvent(1,"r11_mysql_event",ORDER,0,"ORDER_TIMEOUT",now.minusMinutes(30),ORDER,now.minusMinutes(1));}
 int number(String sql){return Objects.requireNonNull(jdbc.queryForObject(sql,Integer.class));}
 void cancelledExactlyOnce(){
  assertEquals(4,number("SELECT status FROM oms_order WHERE id="+ORDER));
  assertEquals(10,number("SELECT stock FROM pms_sku_stock WHERE id="+SKU));
  assertEquals(0,number("SELECT lock_stock FROM pms_sku_stock WHERE id="+SKU));
  assertEquals(1000,number("SELECT integration_points FROM ums_member_account WHERE id="+MEMBER));
  assertEquals(0,number("SELECT frozen_points FROM ums_member_account WHERE id="+MEMBER));
  assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id="+ORDER+" AND event_type='ORDER_CANCELLED'"));
 }
 static void await(CountDownLatch latch){try{assertTrue(latch.await(8,TimeUnit.SECONDS));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}
 @Test void independentConnectionsRaceToCancelOnce()throws Exception{
  var a=new Actor("mysql-A");var b=new Actor("mysql-B");var barrier=new CyclicBarrier(2);
  Runnable captured=()->{try{barrier.await(8,TimeUnit.SECONDS);}catch(Exception e){throw new IllegalStateException(e);}};
  a.selected=captured;b.selected=captured;var pool=Executors.newFixedThreadPool(2);
  try{var x=pool.submit(a.scan::scanWindow);var y=pool.submit(b.scan::scanWindow);var ra=x.get(12,TimeUnit.SECONDS);var rb=y.get(12,TimeUnit.SECONDS);assertEquals(1,ra.cancelled()+rb.cancelled());assertEquals(1,ra.alreadyCancelled()+rb.alreadyCancelled());cancelledExactlyOnce();}
  finally{pool.shutdownNow();}
 }
 @Test void paymentWinsWhileScanHoldsOnlyAnUnlockedCandidate()throws Exception{
  var a=new Actor("scan");var b=new Actor("pay");var selected=new CountDownLatch(1);var release=new CountDownLatch(1);a.selected=()->{selected.countDown();await(release);};var pool=Executors.newSingleThreadExecutor();
  try{var result=pool.submit(a.scan::scanWindow);await(selected);b.pay.confirmPaid(fact());release.countDown();assertEquals(1,result.get(12,TimeUnit.SECONDS).skipped());assertEquals(1,number("SELECT status FROM oms_order WHERE id="+ORDER));assertEquals(8,number("SELECT stock FROM pms_sku_stock WHERE id="+SKU));assertEquals(900,number("SELECT integration_points FROM ums_member_account WHERE id="+MEMBER));}
  finally{release.countDown();pool.shutdownNow();}
 }
 @Test void scanWinsAndLatePaymentIsCompensatedOnce()throws Exception{
  var a=new Actor("scan");var b=new Actor("pay");assertEquals(1,a.scan.scanWindow().cancelled());b.pay.confirmPaid(fact());b.pay.confirmPaid(fact());cancelledExactlyOnce();assertEquals(1,number("SELECT COUNT(*) FROM payment_refund_task WHERE order_id="+ORDER));
 }
 @Test void resourceFailureRollsBackThenAnotherActorRecovers()throws Exception{
  var a=new Actor("failure");var b=new Actor("recovery");a.fail="unfreezePoints";assertEquals(1,a.scan.scanWindow().failed());assertEquals(0,number("SELECT status FROM oms_order WHERE id="+ORDER));assertEquals(2,number("SELECT lock_stock FROM pms_sku_stock WHERE id="+SKU));assertEquals("HELD",jdbc.queryForObject("SELECT state FROM sms_member_coupon WHERE id="+COUPON,String.class));assertEquals(1,b.scan.scanWindow().cancelled());cancelledExactlyOnce();
 }
 @Test void mqInboxCommitAndStaleScanDoNotReleaseTwice()throws Exception{
  var a=new Actor("scan");var b=new Actor("mq");var selected=new CountDownLatch(1);var release=new CountDownLatch(1);a.selected=()->{selected.countDown();await(release);};var pool=Executors.newSingleThreadExecutor();
  try{var result=pool.submit(a.scan::scanWindow);await(selected);b.inbox.process(EventCodec.TIMEOUT,event());release.countDown();assertEquals(1,result.get(12,TimeUnit.SECONDS).alreadyCancelled());b.inbox.process(EventCodec.TIMEOUT,event());cancelledExactlyOnce();assertEquals(1,number("SELECT COUNT(*) FROM inbox_event WHERE event_id='r11_mysql_event'"));}
  finally{release.countDown();pool.shutdownNow();}
 }
 @Test void inboxAndResourcesRollBackTogetherBeforeScannerRecovery()throws Exception{
  var a=new Actor("mq-failure");var b=new Actor("scan");a.fail="unfreezePoints";assertThrows(RuntimeException.class,()->a.inbox.process(EventCodec.TIMEOUT,event()));assertEquals(0,number("SELECT COUNT(*) FROM inbox_event WHERE event_id='r11_mysql_event'"));assertEquals(0,number("SELECT status FROM oms_order WHERE id="+ORDER));b.scan.scanWindow();a.fail="";a.inbox.process(EventCodec.TIMEOUT,event());cancelledExactlyOnce();assertEquals(1,number("SELECT COUNT(*) FROM inbox_event WHERE event_id='r11_mysql_event'"));
 }
 @Test void expiredPublishLeaseCanBeReclaimedAndOldAttemptCannotFinish()throws Exception{
  var a=new Actor("publisher-A");var b=new Actor("publisher-B");a.scan.scanWindow();
  var old=a.claims.claim();assertNotNull(old);
  jdbc.update("UPDATE outbox_event SET lease_until=? WHERE id=? AND publish_attempt_id=?",LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).minusSeconds(1),old.id(),old.attemptId());
  var fresh=b.claims.claim();assertNotNull(fresh);assertEquals(old.id(),fresh.id());assertNotEquals(old.attemptId(),fresh.attemptId());
  assertFalse(a.claims.finish(old,true,null,false));assertTrue(b.claims.finish(fresh,true,null,false));
  assertEquals("SENT",jdbc.queryForObject("SELECT state FROM outbox_event WHERE id=?",String.class,old.id()));
 }
 @Test void expiredFailureLeaseIsReclaimedBeforeInboxRecovery()throws Exception{
  var a=new Actor("retry-A");var b=new Actor("retry-B");var body=new EventCodec(new ObjectMapper()).encode(event());
  a.failures.retain(EventCodec.TIMEOUT,body,new IllegalStateException("isolated fixture"));
  String key=EventCodec.failureKey(EventCodec.TIMEOUT,body);var past=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).minusSeconds(1);
  jdbc.update("UPDATE inbox_failure SET next_attempt_at=? WHERE failure_key=?",past,key);
  var old=a.failures.claim();assertNotNull(old);
  jdbc.update("UPDATE inbox_failure SET lease_until=? WHERE failure_key=? AND claim_token=?",past,key,old.token());
  var fresh=b.failures.claim();assertNotNull(fresh);assertNotEquals(old.token(),fresh.token());
  b.inbox.process(fresh.consumer(),new EventCodec(new ObjectMapper()).decode(fresh.body()));
  assertFalse(a.failures.finish(old,null));assertTrue(b.failures.finish(fresh,null));cancelledExactlyOnce();
 }
}

