package com.yuan.mallportal.lifecycle;
import com.yuan.mallportal.member.exception.OrderPlacementConflictException;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.springframework.transaction.annotation.*;
public class OrderPaymentTxService {
 private final OrderLifecycleMapper mapper;private final OrderResourcesService resources;private final Clock clock;
 public OrderPaymentTxService(OrderLifecycleMapper m,OrderResourcesService r,Clock c){mapper=m;resources=r;clock=c;}
 @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
 public LifecycleResult confirmPaid(PaymentFact fact){
  if(fact==null)throw new IllegalArgumentException("支付事实不能为空");
  var seed=mapper.findBySn(fact.orderSn());if(seed==null)throw new OrderNotFoundException();
  if(mapper.lockMember(seed.memberId())==null)throw new IllegalStateException("订单会员丢失");
  var order=mapper.lockOrder(seed.id());if(order==null||!order.orderSn().equals(fact.orderSn()))throw new OrderNotFoundException();
  if(order.payAmount().compareTo(fact.amount())!=0)throw new OrderPlacementConflictException();
  String hash=hash(fact.paymentCanonical());
  var prior=mapper.paymentByEvent(fact.eventId());
  if(prior==null)prior=mapper.paymentById(fact.paymentId());
  if(prior!=null){
   if(prior.orderId()!=order.id()||!prior.paymentId().equals(fact.paymentId())||!prior.fingerprint().equals(hash))throw new OrderPlacementConflictException();
   return new LifecycleResult(order.id(),order.status(),prior.outcome());
  }
  var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
  if(fact.paidAtUtc().isAfter(now.plusMinutes(5)))throw new IllegalArgumentException("支付时间无效");
  String outcome;
  if(order.status()==0){
   OrderResourcesService.one(mapper.markPaid(order.id(),fact.paymentId(),now));
   resources.settle(order,true);outcome="PAID";
   OrderResourcesService.one(mapper.appendEvent(order.id(),UUID.randomUUID().toString(),"ORDER_PAID",now));
  }else if(order.status()==4||(order.status()>=1&&order.status()<=3)){
   // A second distinct payment or a payment after cancellation needs compensation, not stock reacquisition.
   outcome="REFUND_PENDING";
   OrderResourcesService.one(mapper.insertRefund(order.id(),fact.paymentId(),fact.amount(),now));
   OrderResourcesService.one(mapper.appendEvent(order.id(),UUID.randomUUID().toString(),"REFUND_REQUIRED",now));
  }else throw new OrderPlacementConflictException();
  OrderResourcesService.one(mapper.insertPayment(fact,order.id(),hash,outcome,now));
  return new LifecycleResult(order.id(),outcome.equals("PAID")?1:order.status(),outcome);
 }
 static String hash(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
