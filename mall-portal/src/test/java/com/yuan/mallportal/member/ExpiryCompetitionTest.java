package com.yuan.mallportal.member;

import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.messaging.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;

/** Two independent proxy graphs share a coarse-lock memory DB. This is NOT a MySQL row-lock proof. */
class ExpiryCompetitionTest {
 static final Clock CLOCK=ExpiryScanTest.CLOCK;
 static final LocalDateTime NOW=ExpiryScanTest.NOW;
 static class Data {
  int status=0,stock=10,locked=2,points=1000,frozen=100,events,refunds;
  String coupon="HELD",hold="HELD",payment;
  Map<String,PaymentRecord> payments=new HashMap<>();
  Map<String,InboxReceipt> receipts=new HashMap<>();
  Data copy(){var n=new Data();n.status=status;n.stock=stock;n.locked=locked;n.points=points;n.frozen=frozen;n.events=events;n.refunds=refunds;n.coupon=coupon;n.hold=hold;n.payment=payment;n.payments=new HashMap<>(payments);n.receipts=new HashMap<>(receipts);return n;}
  OrderState order(){return new OrderState(42,8,"r11_order",status,new BigDecimal("100.00"),501L,100,NOW.minusMinutes(1),payment);}
 }
 static class World {
  volatile Data committed=new Data();
  final ReentrantLock gate=new ReentrantLock();
 }
 static class State implements SmartTransactionObject {
  boolean active,rollback;Data pending;
  public boolean isRollbackOnly(){return rollback;}public void flush(){}
 }
 static class Actor {
  final World world;final ThreadLocal<State> local=ThreadLocal.withInitial(State::new);
  String fail="";Runnable afterCandidate=()->{};
  final AbstractPlatformTransactionManager manager;
  final OrderLifecycleMapper mapper;final MessagingDao inboxMapper;
  final OrderCancelTxService cancel;final OrderPaymentTxService payment;
  final InboxTxService inbox;final OrderExpiryService scanner;
  @SuppressWarnings("unchecked") <T>T proxy(T target){var advice=new TransactionInterceptor();advice.setTransactionManager(manager);advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());advice.afterPropertiesSet();var p=new ProxyFactory(target);p.setProxyTargetClass(true);p.addAdvice(advice);return (T)p.getProxy();}
  Data data(){return local.get().active?local.get().pending:world.committed;}
  Actor(World world,String name){
   this.world=world;
   manager=new AbstractPlatformTransactionManager(){
    protected Object doGetTransaction(){return local.get();}
    protected boolean isExistingTransaction(Object o){return ((State)o).active;}
    protected void doBegin(Object o,TransactionDefinition def){world.gate.lock();var s=(State)o;s.active=true;s.rollback=false;s.pending=world.committed.copy();}
    protected void doCommit(DefaultTransactionStatus tx){world.committed=((State)tx.getTransaction()).pending;}
    protected void doRollback(DefaultTransactionStatus tx){}
    protected void doSetRollbackOnly(DefaultTransactionStatus tx){((State)tx.getTransaction()).rollback=true;}
    protected void doCleanupAfterCompletion(Object o){var s=(State)o;s.active=false;s.pending=null;s.rollback=false;world.gate.unlock();}
   };
   mapper=(OrderLifecycleMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->{
    if(m.getName().equals(fail))return 0;
    var d=data();
    return switch(m.getName()){
     case "maxOrderId"->42L;
     case "expiredPage"->{List<ExpiredOrderCandidate> result=d.status==0&&a[2]==null?List.of(new ExpiredOrderCandidate(42,NOW.minusMinutes(1))):List.of();if(!result.isEmpty())afterCandidate.run();yield result;}
     case "hasExpiredAfter"->false;
     case "findById","lockOrder","findBySn"->d.order();
     case "lockMember"->8L;
     case "items"->List.of(new StockLine(101,2));
     case "markCancelled"->{assertEquals(0,d.status);d.status=4;yield 1;}
     case "markPaid"->{assertEquals(0,d.status);d.status=1;d.payment=(String)a[1];yield 1;}
     case "releaseStock"->{assertEquals(2,d.locked);d.locked-=2;yield 1;}
     case "consumeStock"->{assertEquals(2,d.locked);d.stock-=2;d.locked-=2;yield 1;}
     case "releaseCoupon"->{assertEquals("HELD",d.coupon);d.coupon="AVAILABLE";yield 1;}
     case "useCoupon"->{assertEquals("HELD",d.coupon);d.coupon="USED";yield 1;}
     case "settlePoints"->{assertEquals("HELD",d.hold);d.hold=(String)a[3];yield 1;}
     case "unfreezePoints"->{d.frozen-=100;yield 1;}
     case "deductPoints"->{d.points-=100;d.frozen-=100;yield 1;}
     case "appendEvent"->{d.events++;yield 1;}
     case "paymentByEvent"->d.payments.get("e"+a[0]);
     case "paymentById"->d.payments.get("p"+a[0]);
     case "insertPayment"->{var f=(PaymentFact)a[0];var r=new PaymentRecord(1,f.eventId(),f.paymentId(),42,(String)a[2],(String)a[3]);d.payments.put("e"+f.eventId(),r);d.payments.put("p"+f.paymentId(),r);yield 1;}
     case "insertRefund"->{d.refunds++;yield 1;}
     default->throw new AssertionError(m.getName());
    };
   });
   inboxMapper=(MessagingDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{MessagingDao.class},(p,m,a)->{
    assertTrue(local.get().active);
    var d=data();String key=a[0]+":"+a[1];
    return switch(m.getName()){
     case "receive"->{d.receipts.putIfAbsent(key,new InboxReceipt((String)a[2],"RECEIVED"));yield 1;}
     case "lockReceipt"->d.receipts.get(key);
     case "completeReceipt"->{d.receipts.put(key,new InboxReceipt(d.receipts.get(key).payloadHash(),"DONE"));yield 1;}
     default->throw new AssertionError(m.getName());
    };
   });
   var accounts=new MemberAccountService(null){@Override public MemberAccount requireActiveAccount(MemberIdentity i){return new MemberAccount(8,"r11",1,1000,2);}};
   var resources=proxy(new OrderResourcesService(mapper));
   cancel=proxy(new OrderCancelTxService(mapper,resources,accounts,CLOCK));
   payment=proxy(new OrderPaymentTxService(mapper,resources,CLOCK));
   inbox=proxy(new InboxTxService(inboxMapper,new EventCodec(new ObjectMapper()),cancel,mapper,CLOCK));
   scanner=new OrderExpiryService(mapper,cancel,CLOCK,new ExpiryScanSettings(20,2,name));
  }
 }
 static OrderEvent event(){return new OrderEvent(1,"r11_event_0042",42,0,"ORDER_TIMEOUT",NOW.minusMinutes(30),42,NOW.minusMinutes(1));}
 static PaymentFact payment(){return new PaymentFact("r11_pay_event","r11_payment_0042","r11_order","mall_learning","CNY",new BigDecimal("100.00"),NOW);}
 static void await(CountDownLatch latch){try{assertTrue(latch.await(5,TimeUnit.SECONDS));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}
 @Test void twoIndependentScannersCanSelectSameOrderButReleaseOnce()throws Exception{
  var w=new World();var a=new Actor(w,"A");var b=new Actor(w,"B");var barrier=new CyclicBarrier(2);
  Runnable selected=()->{try{barrier.await(5,TimeUnit.SECONDS);}catch(Exception e){throw new IllegalStateException(e);}};
  a.afterCandidate=selected;b.afterCandidate=selected;
  var pool=Executors.newFixedThreadPool(2);
  try{var x=pool.submit(a.scanner::scanWindow);var y=pool.submit(b.scanner::scanWindow);var ra=x.get(5,TimeUnit.SECONDS);var rb=y.get(5,TimeUnit.SECONDS);assertEquals(1,ra.cancelled()+rb.cancelled());assertEquals(1,ra.alreadyCancelled()+rb.alreadyCancelled());assertEquals(4,w.committed.status);assertEquals(0,w.committed.locked);assertEquals(10,w.committed.stock);assertEquals(1000,w.committed.points);assertEquals(1,w.committed.events);}
  finally{pool.shutdownNow();}
 }
 @Test void mqCommitBeforeStaleScanCandidateDoesNotReleaseTwice()throws Exception{
  var w=new World();var scan=new Actor(w,"scan");var mq=new Actor(w,"mq");var selected=new CountDownLatch(1);var proceed=new CountDownLatch(1);
  scan.afterCandidate=()->{selected.countDown();await(proceed);};var pool=Executors.newSingleThreadExecutor();
  try{var f=pool.submit(scan.scanner::scanWindow);await(selected);mq.inbox.process(EventCodec.TIMEOUT,event());proceed.countDown();assertEquals(1,f.get(5,TimeUnit.SECONDS).alreadyCancelled());mq.inbox.process(EventCodec.TIMEOUT,event());assertEquals(1,w.committed.events);assertEquals(1,w.committed.receipts.size());assertEquals(0,w.committed.locked);}
  finally{proceed.countDown();pool.shutdownNow();}
 }
 @Test void paymentWinsBeforeStaleScanAndScanSkipsWithoutRefundOrRelease()throws Exception{
  var w=new World();var scan=new Actor(w,"scan");var pay=new Actor(w,"pay");var selected=new CountDownLatch(1);var proceed=new CountDownLatch(1);
  scan.afterCandidate=()->{selected.countDown();await(proceed);};var pool=Executors.newSingleThreadExecutor();
  try{var f=pool.submit(scan.scanner::scanWindow);await(selected);pay.payment.confirmPaid(payment());proceed.countDown();assertEquals(1,f.get(5,TimeUnit.SECONDS).skipped());assertEquals(1,w.committed.status);assertEquals(8,w.committed.stock);assertEquals(0,w.committed.locked);assertEquals(900,w.committed.points);assertEquals(0,w.committed.frozen);assertEquals("USED",w.committed.coupon);assertEquals(0,w.committed.refunds);}
  finally{proceed.countDown();pool.shutdownNow();}
 }
 @Test void scanWinsThenLatePaymentCreatesOneCompensationWithoutReacquiring(){
  var w=new World();var a=new Actor(w,"scan");var b=new Actor(w,"pay");assertEquals(1,a.scanner.scanWindow().cancelled());b.payment.confirmPaid(payment());b.payment.confirmPaid(payment());assertEquals(4,w.committed.status);assertEquals(10,w.committed.stock);assertEquals(0,w.committed.locked);assertEquals(1000,w.committed.points);assertEquals(0,w.committed.frozen);assertEquals(1,w.committed.refunds);
 }
 @Test void failedScanRollsBackAndOtherInstanceCanRecover(){
  var w=new World();var a=new Actor(w,"A");var b=new Actor(w,"B");a.fail="unfreezePoints";assertEquals(1,a.scanner.scanWindow().failed());assertEquals(0,w.committed.status);assertEquals(2,w.committed.locked);assertEquals("HELD",w.committed.coupon);assertEquals("HELD",w.committed.hold);assertEquals(0,w.committed.events);assertEquals(1,b.scanner.scanWindow().cancelled());assertEquals(1,w.committed.events);
 }
 @Test void failedMqTransactionDoesNotLeaveSuccessReceiptAndScanStillRecovers(){
  var w=new World();var mq=new Actor(w,"mq");var scan=new Actor(w,"scan");mq.fail="releaseStock";assertThrows(RuntimeException.class,()->mq.inbox.process(EventCodec.TIMEOUT,event()));assertTrue(w.committed.receipts.isEmpty());assertEquals(0,w.committed.status);scan.scanner.scanWindow();mq.fail="";mq.inbox.process(EventCodec.TIMEOUT,event());assertEquals(1,w.committed.events);assertEquals("DONE",w.committed.receipts.values().iterator().next().state());
 }
}

