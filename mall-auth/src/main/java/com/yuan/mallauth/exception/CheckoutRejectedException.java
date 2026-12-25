package com.yuan.mallauth.exception;

public class CheckoutRejectedException extends RuntimeException {
    public CheckoutRejectedException() { super("报价参数或购买条件不满足"); }
}
