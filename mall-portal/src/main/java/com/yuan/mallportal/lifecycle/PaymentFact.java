package com.yuan.mallportal.lifecycle;
import java.math.*;
import java.time.LocalDateTime;
public record PaymentFact(String eventId,String paymentId,String orderSn,String merchant,String currency,
 BigDecimal amount,LocalDateTime paidAtUtc) {
 public PaymentFact {
  if(eventId==null||!eventId.matches("[A-Za-z0-9_-]{8,64}")||paymentId==null||!paymentId.matches("[A-Za-z0-9_-]{8,64}")
   ||orderSn==null||!orderSn.matches("[A-Za-z0-9_-]{1,64}")||merchant==null||!merchant.matches("[A-Za-z0-9_-]{1,64}")
   ||currency==null||!currency.matches("[A-Z]{3}")||amount==null||amount.signum()<0||paidAtUtc==null)
   throw new IllegalArgumentException("支付事实字段无效");
  amount=amount.setScale(2,RoundingMode.UNNECESSARY);
  if(amount.precision()>18)throw new IllegalArgumentException("支付金额超限");
  paidAtUtc=paidAtUtc.truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
 }
 public String canonical(){return eventId+"\n"+paymentCanonical();}
 public String paymentCanonical(){return paymentId+"\n"+orderSn+"\n"+merchant+"\n"+currency+"\n"+amount.toPlainString()+"\n"+paidAtUtc.format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS"));}
}
