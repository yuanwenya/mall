package com.yuan.mallportal.messaging;
import com.yuan.mallportal.lifecycle.*;
import java.time.Clock;
import java.nio.charset.StandardCharsets;
import org.springframework.transaction.annotation.*;

public class InboxTxService {
 private final MessagingDao dao;private final EventCodec codec;private final OrderCancelTxService cancel;
 private final OrderLifecycleMapper orders;private final Clock clock;
 public InboxTxService(MessagingDao d,EventCodec c,OrderCancelTxService t,OrderLifecycleMapper o,Clock k){dao=d;codec=c;cancel=t;orders=o;clock=k;}
 @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
 public void process(String consumer,OrderEvent event){
  boolean timeout=EventCodec.TIMEOUT.equals(consumer);
  if((!timeout&&!EventCodec.LIFECYCLE.equals(consumer))||timeout!=event.eventType().equals("ORDER_TIMEOUT"))throw new InvalidOrderEventException();
  byte[] canonical=codec.encode(event);
  dao.receive(consumer,event.eventId(),EventCodec.hash(canonical),new String(canonical,StandardCharsets.UTF_8),MessageTimes.now(clock));
  var receipt=dao.lockReceipt(consumer,event.eventId());
  if(receipt==null||!receipt.payloadHash().equals(EventCodec.hash(canonical)))throw new InvalidOrderEventException();
  if("DONE".equals(receipt.state()))return;
  if(timeout){
   var outcome=cancel.cancelExpired(event.orderId()); // REQUIRED joins this same transaction.
   if("NOT_DUE".equals(outcome.outcome())){
    var order=orders.findById(event.orderId());if(order==null)throw new OrderNotFoundException();
    throw new EarlyOrderEventException(order.expireAt());
   }
  }
  // Other lifecycle events are durably observed, not payment/refund commands.
  MessageTimes.one(dao.completeReceipt(consumer,event.eventId(),MessageTimes.now(clock)));
 }
}

