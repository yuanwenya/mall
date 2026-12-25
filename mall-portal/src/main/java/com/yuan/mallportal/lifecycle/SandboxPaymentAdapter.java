package com.yuan.mallportal.lifecycle;
import java.math.BigDecimal;
import java.util.concurrent.ConcurrentHashMap;
/** In-process learning provider. Lost memory means UNKNOWN, never a fabricated payment failure. */
public class SandboxPaymentAdapter implements PaymentAdapter {
 private final ConcurrentHashMap<String,PaymentFact> paid=new ConcurrentHashMap<>();
 private final ConcurrentHashMap<String,String> refunds=new ConcurrentHashMap<>();
 public void acceptVerified(PaymentFact fact){paid.compute(fact.orderSn(),(key,old)->old==null?fact:old);}
 public PaymentFact query(String orderSn){return paid.get(orderSn);}
 public void refund(String key,String paymentId,BigDecimal amount){
  String value=paymentId+":"+amount.toPlainString();String old=refunds.putIfAbsent(key,value);
  if(old!=null&&!old.equals(value))throw new IllegalArgumentException("退款键参数冲突");
 }
}
