package com.yuan.mallportal.lifecycle;
public record PaymentRecord(long id,String eventId,String paymentId,long orderId,String fingerprint,String outcome) { }
