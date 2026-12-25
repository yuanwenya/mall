package com.yuan.mallportal.lifecycle;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public record OrderState(long id,long memberId,String orderSn,int status,BigDecimal payAmount,
 Long memberCouponId,long usedPoints,LocalDateTime expireAt,String providerPaymentId) { }
