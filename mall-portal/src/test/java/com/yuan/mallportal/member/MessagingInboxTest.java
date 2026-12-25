package com.yuan.mallportal.member;
import com.yuan.mallportal.messaging.*;
import com.yuan.mallportal.lifecycle.*;
import java.lang.reflect.Proxy;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;

class MessagingInboxTest {
 static class Fixture {
  final OrderLifecycleTest.Fixture order=new OrderLifecycleTest.Fixture();
  final Map<String,InboxReceipt> receipts=new HashMap<>();
  final Map<String,String> failures=new HashMap<>();
  final MessagingDao dao=(MessagingDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{MessagingDao.class},(p,m,a)->{
   switch(m.getName()){
    case "receive":{
     String key=a[0]+":"+a[1];
     if(!receipts.containsKey(key)){
      receipts.put(key,new InboxReceipt((String)a[2],"RECEIVED"));
      TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCompletion(int status){if(status!=STATUS_COMMITTED)receipts.remove(key);}});
     }return 1;
    }
    case "lockReceipt":return receipts.get(a[0]+":"+a[1]);
    case "completeReceipt":{String key=a[0]+":"+a[1];var old=receipts.get(key);receipts.put(key,new InboxReceipt(old.payloadHash(),"DONE"));return 1;}
    case "saveFailure":failures.put((String)a[0],(String)a[3]);return 1;
    default:throw new AssertionError(m.getName());
   }
  });
  final InboxTxService inbox=order.proxy(new InboxTxService(dao,MessagingPublisherTest.CODEC,order.cancel,order.mapper,OrderLifecycleTest.CLOCK));
  OrderEvent event(){return new OrderEvent(1,"event_0001",42,0,"ORDER_TIMEOUT",OrderLifecycleTest.NOW.minusMinutes(30),42,OrderLifecycleTest.NOW.minusMinutes(1));}
 }
 @Test void receiptAndCancelCommitTogetherAndDuplicateDoesNotReleaseTwice(){var f=new Fixture();f.inbox.process(EventCodec.TIMEOUT,f.event());assertEquals(4,f.order.order.status());assertEquals(0,f.order.locked);assertEquals("DONE",f.receipts.get(EventCodec.TIMEOUT+":event_0001").state());assertEquals(1,f.order.commits);f.inbox.process(EventCodec.TIMEOUT,f.event());assertEquals(1,f.order.events);assertEquals(10,f.order.stock);assertEquals(1000,f.order.total);}
 @Test void resourceFailureRollsBackBothBusinessAndInboxThenCanRetry(){var f=new Fixture();f.order.fail="unfreezePoints";assertThrows(RuntimeException.class,()->f.inbox.process(EventCodec.TIMEOUT,f.event()));assertTrue(f.receipts.isEmpty());assertEquals(0,f.order.order.status());assertEquals(2,f.order.locked);f.order.fail="";f.inbox.process(EventCodec.TIMEOUT,f.event());assertEquals(4,f.order.order.status());assertEquals(1,f.order.events);}
 @Test void earlyDeliveryUsesDatabaseExpiryAndDoesNotCommitSuccessfulReceipt(){var f=new Fixture();var old=f.order.order;f.order.order=new OrderState(42,8,"order42",0,old.payAmount(),501L,100,OrderLifecycleTest.NOW.plusMinutes(15),null);var ex=assertThrows(EarlyOrderEventException.class,()->f.inbox.process(EventCodec.TIMEOUT,f.event()));assertEquals(f.order.order.expireAt(),ex.retryAt());assertEquals(0,f.order.order.status());assertTrue(f.receipts.isEmpty());assertEquals(2,f.order.locked);}
 @Test void changedPayloadForSameEventIsNotAcceptedAsDuplicate(){var f=new Fixture();f.inbox.process(EventCodec.TIMEOUT,f.event());var e=f.event();var changed=new OrderEvent(1,e.eventId(),42,0,e.eventType(),e.occurredAt().plusSeconds(1),42,e.expireAtUtc());assertThrows(InvalidOrderEventException.class,()->f.inbox.process(EventCodec.TIMEOUT,changed));assertEquals(1,f.order.events);}
 @Test void paidOrderTimeoutCommitsObservationButNeverReleasesResources(){var f=new Fixture();f.order.paid.confirmPaid(OrderLifecycleTest.fact("payment_event_1","payment_0001"));f.inbox.process(EventCodec.TIMEOUT,f.event());assertEquals(1,f.order.order.status());assertEquals(8,f.order.stock);assertEquals(0,f.order.locked);assertEquals("USED",f.order.coupon);}
 @Test void lifecycleObservationDoesNotExecutePaymentOrCancellation(){var f=new Fixture();var e=new OrderEvent(1,"event_0002",42,1,"ORDER_PAID",OrderLifecycleTest.NOW,42,null);f.inbox.process(EventCodec.LIFECYCLE,e);assertEquals(0,f.order.order.status());assertEquals(0,f.order.events);assertEquals("DONE",f.receipts.get(EventCodec.LIFECYCLE+":event_0002").state());}
 @Test void wrongConsumerRouteCannotExecuteBusiness(){var f=new Fixture();assertThrows(InvalidOrderEventException.class,()->f.inbox.process(EventCodec.LIFECYCLE,f.event()));assertTrue(f.receipts.isEmpty());}
 @Test void failedBusinessCanBeRetainedInIndependentCommittedTransaction(){var f=new Fixture();f.order.fail="releaseStock";var error=assertThrows(RuntimeException.class,()->f.inbox.process(EventCodec.TIMEOUT,f.event()));var tx=f.order.proxy(new MessageFailureTxService(f.dao,OrderLifecycleTest.CLOCK));tx.retain(EventCodec.TIMEOUT,MessagingPublisherTest.CODEC.encode(f.event()),error);assertEquals(List.of("RETRY"),new ArrayList<>(f.failures.values()));assertEquals(0,f.order.order.status());assertTrue(f.receipts.isEmpty());}
}

