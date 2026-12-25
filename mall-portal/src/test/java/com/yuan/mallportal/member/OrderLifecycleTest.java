package com.yuan.mallportal.member;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.MemberAccountService;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import static org.junit.jupiter.api.Assertions.*;

/** Spring propagation plus memory restoration and signed sandbox facts. No external services. */
class OrderLifecycleTest {
 static final Clock CLOCK=Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"),ZoneOffset.UTC);
 static final LocalDateTime NOW=LocalDateTime.ofInstant(CLOCK.instant(),ZoneOffset.UTC);
 static final MemberIdentity MEMBER=new MemberIdentity(8,"sample","member",2);
 static PaymentFact fact(String event,String payment){return new PaymentFact(event,payment,"order42","mall_learning","CNY",new BigDecimal("100"),NOW);}
 static class Tx implements SmartTransactionObject {boolean active,rollback;public boolean isRollbackOnly(){return rollback;}public void flush(){}}
 static class Fixture {
  OrderState order=new OrderState(42,8,"order42",0,new BigDecimal("100"),501L,100,NOW.minusMinutes(1),null);
  int stock=10,locked=2,total=1000,frozen=100,events,refunds,commits,rollbacks;
  String coupon="HELD",hold="HELD",fail="";
  final Map<String,PaymentRecord> payments=new HashMap<>();final Tx state=new Tx();
  final AbstractPlatformTransactionManager manager;final OrderLifecycleMapper mapper;
  final OrderCancelTxService cancel;final OrderPaymentTxService paid;
  @SuppressWarnings("unchecked") <T>T proxy(T target){var i=new TransactionInterceptor();i.setTransactionManager(manager);i.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());i.afterPropertiesSet();var p=new ProxyFactory(target);p.setProxyTargetClass(true);p.addAdvice(i);return (T)p.getProxy();}
  Fixture(){
   manager=new AbstractPlatformTransactionManager(){
    OrderState before;int[] nums;String c,h;Map<String,PaymentRecord> previous;
    protected Object doGetTransaction(){return state;}protected boolean isExistingTransaction(Object o){return state.active;}
    protected void doBegin(Object o,TransactionDefinition d){state.active=true;state.rollback=false;before=order;nums=new int[]{stock,locked,total,frozen,events,refunds};c=coupon;h=hold;previous=new HashMap<>(payments);}
    protected void doCommit(DefaultTransactionStatus s){commits++;}
    protected void doRollback(DefaultTransactionStatus s){order=before;stock=nums[0];locked=nums[1];total=nums[2];frozen=nums[3];events=nums[4];refunds=nums[5];coupon=c;hold=h;payments.clear();payments.putAll(previous);rollbacks++;}
    protected void doSetRollbackOnly(DefaultTransactionStatus s){state.rollback=true;}
    protected void doCleanupAfterCompletion(Object o){state.active=false;state.rollback=false;}
   };
   mapper=(OrderLifecycleMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->{
    String name=m.getName();if(name.equals(fail))return 0;
    return switch(name){
     case "findById","lockOrder"->order!=null&&order.id()==(long)a[0]?order:null;
     case "findBySn"->order!=null&&order.orderSn().equals(a[0])?order:null;
     case "lockMember"->8L;
     case "items"->List.of(new StockLine(101,2));
     case "markPaid"->{order=new OrderState(42,8,"order42",1,order.payAmount(),501L,100,order.expireAt(),(String)a[1]);yield 1;}
     case "markCancelled"->{order=new OrderState(42,8,"order42",4,order.payAmount(),501L,100,order.expireAt(),null);yield 1;}
     case "consumeStock"->{stock-=2;locked-=2;yield 1;}
     case "releaseStock"->{locked-=2;yield 1;}
     case "useCoupon"->{coupon="USED";yield 1;}
     case "releaseCoupon"->{coupon="AVAILABLE";yield 1;}
     case "settlePoints"->{hold=(String)a[3];yield 1;}
     case "deductPoints"->{total-=100;frozen-=100;yield 1;}
     case "unfreezePoints"->{frozen-=100;yield 1;}
     case "paymentByEvent"->payments.get("e"+a[0]);
     case "paymentById"->payments.get("p"+a[0]);
     case "insertPayment"->{var f=(PaymentFact)a[0];var r=new PaymentRecord(1,f.eventId(),f.paymentId(),42,(String)a[2],(String)a[3]);payments.put("e"+f.eventId(),r);payments.put("p"+f.paymentId(),r);yield 1;}
     case "insertRefund"->{refunds++;yield 1;}
     case "appendEvent"->{events++;yield 1;}
     default->throw new AssertionError(name);
    };
   });
   var resources=proxy(new OrderResourcesService(mapper));
   var accounts=new MemberAccountService(null){@Override public MemberAccount requireActiveAccount(MemberIdentity i){return new MemberAccount(i.id(),"sample",1,1000,2);}};
   cancel=proxy(new OrderCancelTxService(mapper,resources,accounts,CLOCK));paid=proxy(new OrderPaymentTxService(mapper,resources,CLOCK));
  }
 }
 @Test void paidConsumesResourcesOnceAndRepeatedEventOrPaymentDoesNotConsumeAgain(){var f=new Fixture();var p=fact("event_0001","payment_0001");assertEquals("PAID",f.paid.confirmPaid(p).outcome());f.paid.confirmPaid(p);f.paid.confirmPaid(fact("event_0002","payment_0001"));assertEquals(8,f.stock);assertEquals(0,f.locked);assertEquals(900,f.total);assertEquals(0,f.frozen);assertEquals("USED",f.coupon);assertEquals(1,f.events);}
 @Test void cancelReleasesWithoutIncreasingTotalAndRepeatsAreHarmless(){var f=new Fixture();f.cancel.cancel(MEMBER,42);f.cancel.cancel(MEMBER,42);assertEquals(10,f.stock);assertEquals(0,f.locked);assertEquals(1000,f.total);assertEquals(0,f.frozen);assertEquals("AVAILABLE",f.coupon);assertEquals("RELEASED",f.hold);assertEquals(1,f.events);}
 @Test void latePaymentRecordsCompensationWithoutReacquiringStock(){var f=new Fixture();f.cancel.cancel(MEMBER,42);f.paid.confirmPaid(fact("event_0001","payment_0001"));f.paid.confirmPaid(fact("event_0001","payment_0001"));assertEquals(4,f.order.status());assertEquals(10,f.stock);assertEquals(0,f.locked);assertEquals(1,f.refunds);}
 @Test void expiryOnlyCancelsWhenDueAndDoesNotCancelPaidOrders(){var f=new Fixture();f.order=new OrderState(42,8,"order42",0,f.order.payAmount(),501L,100,NOW.plusMinutes(1),null);assertEquals("NOT_DUE",f.cancel.cancelExpired(42).outcome());f.paid.confirmPaid(fact("event_0001","payment_0001"));assertEquals("SKIPPED",f.cancel.cancelExpired(42).outcome());assertThrows(RuntimeException.class,()->f.cancel.cancel(MEMBER,42));}
 @Test void everyPaymentFailureRollsBackStateResourcesAndFacts(){for(String stage:List.of("consumeStock","useCoupon","settlePoints","deductPoints","appendEvent","insertPayment")){var f=new Fixture();f.fail=stage;assertThrows(RuntimeException.class,()->f.paid.confirmPaid(fact("event_0001","payment_0001")),stage);assertEquals(0,f.order.status(),stage);assertEquals(10,f.stock,stage);assertEquals(2,f.locked,stage);assertEquals(1000,f.total,stage);assertEquals(100,f.frozen,stage);assertTrue(f.payments.isEmpty(),stage);}}
 @Test void cancelFailureRollsBackAndForeignOrderIsHidden(){var f=new Fixture();f.fail="unfreezePoints";assertThrows(RuntimeException.class,()->f.cancel.cancel(MEMBER,42));assertEquals(0,f.order.status());assertEquals(2,f.locked);assertEquals("HELD",f.coupon);assertThrows(OrderNotFoundException.class,()->f.cancel.cancel(new MemberIdentity(9,"x","member",2),42));}
 @Test void amountMismatchAndReusedEventWithChangedPaymentAreRejected(){var f=new Fixture();assertThrows(RuntimeException.class,()->f.paid.confirmPaid(new PaymentFact("event_0001","payment_0001","order42","mall_learning","CNY",BigDecimal.ONE,NOW)));f.paid.confirmPaid(fact("event_0001","payment_0001"));assertThrows(RuntimeException.class,()->f.paid.confirmPaid(fact("event_0001","payment_0002")));assertEquals(8,f.stock);}
 @Test void secondDistinctPaymentForPaidOrderCreatesRefund(){var f=new Fixture();f.paid.confirmPaid(fact("event_0001","payment_0001"));f.paid.confirmPaid(fact("event_0002","payment_0002"));assertEquals(1,f.order.status());assertEquals(8,f.stock);assertEquals(1,f.refunds);}
 @Test void hmacVerifierRejectsForgeryWrongMerchantAndCurrency()throws Exception{
  String secret="unit_test_only_payment_secret_123456";var v=new PaymentNotifyVerifier(secret,"mall_learning");var p=fact("event_0001","payment_0001");var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));String sig=HexFormat.of().formatHex(mac.doFinal(p.canonical().getBytes(StandardCharsets.UTF_8)));
  assertSame(p,v.verify(p,sig));assertThrows(SecurityException.class,()->v.verify(p,"0".repeat(64)));assertThrows(SecurityException.class,()->v.verify(new PaymentFact(p.eventId(),p.paymentId(),p.orderSn(),"other","CNY",p.amount(),NOW),sig));
  assertThrows(SecurityException.class,()->v.verify(new PaymentFact(p.eventId(),p.paymentId(),p.orderSn(),p.merchant(),"USD",p.amount(),NOW),sig));
  assertTrue(p.paymentCanonical().endsWith("2026-12-07T00:00:00.000"));
 }
 @Test void sandboxQueryUnknownAndRefundKeyIsIdempotent(){var a=new SandboxPaymentAdapter();assertNull(a.query("order42"));var p=fact("event_0001","payment_0001");a.acceptVerified(p);assertEquals(p,a.query("order42"));a.refund("refund_key",p.paymentId(),p.amount());a.refund("refund_key",p.paymentId(),p.amount());assertThrows(IllegalArgumentException.class,()->a.refund("refund_key",p.paymentId(),BigDecimal.ONE));}
 @Test void xmlKeepsConditionalTransitionsAndResourceOwnership()throws Exception{var c=new Configuration();try(var in=getClass().getClassLoader().getResourceAsStream("mapper/OrderLifecycleMapper.xml")){assertNotNull(in);new XMLMapperBuilder(in,c,"lifecycle",c.getSqlFragments()).parse();}var args=Map.of("id",42L,"memberId",8L,"couponId",501L,"quantity",2,"skuId",101L,"points",100L,"state","USED","paymentId","payment_0001","now",NOW);String prefix="com.yuan.mallportal.lifecycle.OrderLifecycleMapper.";assertTrue(c.getMappedStatement(prefix+"markPaid").getBoundSql(args).getSql().contains("AND status=0"));assertTrue(c.getMappedStatement(prefix+"releaseCoupon").getBoundSql(args).getSql().contains("held_order_id=?"));assertTrue(c.getMappedStatement(prefix+"consumeStock").getBoundSql(args).getSql().contains("stock=stock-?"));assertTrue(c.getMappedStatement(prefix+"releaseStock").getBoundSql(args).getSql().contains("SET lock_stock="));}
}
