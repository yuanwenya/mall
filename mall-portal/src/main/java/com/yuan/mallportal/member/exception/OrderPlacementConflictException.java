package com.yuan.mallportal.member.exception;

public class OrderPlacementConflictException extends RuntimeException {
    public OrderPlacementConflictException() { super("订单请求或资源状态已变化，请核对后重试"); }
    public OrderPlacementConflictException(Throwable cause) { super("订单请求或资源状态已变化，请核对后重试", cause); }
}
