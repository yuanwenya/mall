package com.yuan.mallportal.messaging;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
public class InboxRecoveryJob {
 private static final Logger log=LoggerFactory.getLogger(InboxRecoveryJob.class);
 private final MessageFailureTxService failures;private final InboxTxService inbox;private final EventCodec codec;
 public InboxRecoveryJob(MessageFailureTxService f,InboxTxService i,EventCodec c){failures=f;inbox=i;codec=c;}
 @Scheduled(fixedDelayString="${mall.messaging.retry-poll-ms:5000}",initialDelayString="${mall.messaging.initial-delay-ms:10000}")
 public void runBatch(){
  if(TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Recovery must not own an outer transaction");
  for(int i=0;i<20;i++){
   try {
    var row=failures.claim();if(row==null)return;
    RuntimeException failure=null;
    try{inbox.process(row.consumer(),codec.decode(row.body()));}catch(RuntimeException e){failure=e;}
    if(!failures.finish(row,failure))log.warn("staleInboxCompletion key={}",row.key());
   }catch(RuntimeException e){log.error("inboxRecoveryStopped type={}",e.getClass().getSimpleName());return;}
  }
 }
}

