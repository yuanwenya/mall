package com.yuan.mallauth.exception;

public class CouponQueryRejectedException extends RuntimeException {
    public CouponQueryRejectedException() { super("优惠券查询参数无效"); }
}
