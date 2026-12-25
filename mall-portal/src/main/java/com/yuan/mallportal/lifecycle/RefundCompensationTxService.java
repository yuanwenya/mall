package com.yuan.mallportal.lifecycle;
import java.time.*;
import java.util.UUID;
import org.springframework.transaction.annotation.*;
public class RefundCompensationTxService {
 private final OrderLifecycleMapper mapper;private final Clock clock;
 public RefundCompensationTxService(OrderLifecycleMapper m,Clock c){mapper=m;clock=c;}
 private LocalDateTime now(){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);}
 @Transactional(rollbackFor=Exception.class)
 public RefundTask claim(){
  var now=now();var row=mapper.dueRefund(now);if(row==null)return null;
  if(row.attempts()>=10){OrderResourcesService.one(mapper.deadRefund(row.id()));return null;}
  String token=UUID.randomUUID().toString();
  OrderResourcesService.one(mapper.claimRefund(row.id(),token,now,now.plusSeconds(60)));
  return new RefundTask(row.id(),row.orderId(),row.paymentId(),row.amount(),row.attempts()+1,token);
 }
 @Transactional(rollbackFor=Exception.class)
 public boolean finish(RefundTask task,boolean success,String error){
  String state=success?"DONE":task.attempts()>=10?"DEAD":"RETRY";
  return mapper.finishRefund(task.id(),task.claimToken(),state,now().plusSeconds(30),error)==1;
 }
}
