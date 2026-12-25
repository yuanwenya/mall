package com.yuan.mallportal.messaging;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
public class OutboxDispatchJob {
 private static final Logger log=LoggerFactory.getLogger(OutboxDispatchJob.class);
 private final OutboxClaimService claims;private final RabbitEventPublisher publisher;
 public OutboxDispatchJob(OutboxClaimService c,RabbitEventPublisher p){claims=c;publisher=p;}
 @Scheduled(fixedDelayString="${mall.messaging.publish-poll-ms:1000}",initialDelayString="${mall.messaging.initial-delay-ms:10000}")
 public void dispatchBatch(){
  if(TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Dispatch must not own an outer transaction");
  for(int i=0;i<20;i++){
   try {
    var row=claims.claim();if(row==null)return;
    boolean ok=false,permanent=false;String error=null;
    try{var result=publisher.publish(row);ok=result.accepted();error=result.error();}
    catch(RuntimeException e){permanent=e instanceof InvalidOrderEventException;error=e.getClass().getSimpleName();}
    if(!claims.finish(row,ok,error,permanent))log.warn("stalePublishConfirm event={} attempt={}",row.eventId(),row.attemptId());
    else if(!ok&&(permanent||row.attempts()>=10))log.error("outboxDead event={} attempts={}",row.eventId(),row.attempts());
    if(Thread.currentThread().isInterrupted())return;
   }catch(RuntimeException e){log.error("outboxDispatchStopped type={}",e.getClass().getSimpleName());return;}
  }
 }
}

