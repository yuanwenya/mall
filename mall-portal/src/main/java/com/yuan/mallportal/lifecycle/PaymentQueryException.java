package com.yuan.mallportal.lifecycle;
public class PaymentQueryException extends RuntimeException { public PaymentQueryException(Throwable cause){super("支付查询结果未知",cause);} }
