package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import org.springframework.web.bind.annotation.*;
/** Registered only by the local/test or explicitly selected sandbox configuration. */
@RestController
@RequestMapping("/payment")
public class PaymentController {
 private final PaymentNotifyVerifier verifier;private final PaymentAdapter adapter;private final OrderPaymentTxService payments;
 private final MemberSessionReader members;private final OrderReadService orders;
 public PaymentController(PaymentNotifyVerifier v,PaymentAdapter a,OrderPaymentTxService p,MemberSessionReader m,OrderReadService r){verifier=v;adapter=a;payments=p;members=m;orders=r;}
 @PostMapping("/notify")
 public LifecycleResult notify(@RequestBody PaymentFact fact,@RequestHeader("X-Payment-Signature")String signature){
  var verified=verifier.verify(fact,signature);adapter.acceptVerified(verified);return payments.confirmPaid(verified);
 }
 public record QueryResult(String providerStatus,LifecycleResult order){}
 @GetMapping("/query/{orderSn}")
 public QueryResult query(@PathVariable("orderSn")String sn){
  var order=orders.ownedBySn(members.current(),sn);PaymentFact fact;
  try{fact=adapter.query(sn);}catch(RuntimeException e){throw new PaymentQueryException(e);}
  if(fact==null)return new QueryResult("UNKNOWN",new LifecycleResult(order.id(),order.status(),"NO_PROVIDER_FACT"));
  return new QueryResult("PAID",payments.confirmPaid(fact));
 }
}
