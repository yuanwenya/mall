package com.yuan.mallportal.lifecycle;
import java.math.BigDecimal;
public interface PaymentAdapter {
 void acceptVerified(PaymentFact fact);
 PaymentFact query(String orderSn);
 void refund(String refundKey,String paymentId,BigDecimal amount);
}
