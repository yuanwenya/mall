package com.yuan.mallportal.lifecycle;
import java.math.BigDecimal;
public record RefundTask(long id,long orderId,String paymentId,BigDecimal amount,int attempts,String claimToken) { }
