package com.yuan.mallportal.lifecycle;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
/** External refund outside the claim transaction; stable key tolerates crash after provider success. */
public class RefundCompensationService {
 private static final Logger log=LoggerFactory.getLogger(RefundCompensationService.class);
 private final RefundCompensationTxService tx;private final PaymentAdapter adapter;
 public RefundCompensationService(RefundCompensationTxService tx,PaymentAdapter adapter){this.tx=tx;this.adapter=adapter;}
 public int runBatch(){
  int processed=0;
  for(int n=0;n<20;n++){
   var task=tx.claim();if(task==null)break;
   boolean ok=true;String error=null;
   try{adapter.refund("refund_"+task.paymentId(),task.paymentId(),task.amount());}
   catch(RuntimeException failure){ok=false;error=failure.getClass().getSimpleName();log.warn("refundTask={} attempt={} providerFailure={}",task.id(),task.attempts(),error);}
   if(!tx.finish(task,ok,error))log.warn("refundTask={} completion ignored due to stale claim",task.id());
   processed++;
  }
  return processed;
 }
}
