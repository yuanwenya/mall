package com.yuan.mallportal.member.exception;

public class CartConflictException extends RuntimeException {
    public CartConflictException() { super("购物车已变化或当前状态不可修改，请刷新后重试"); }
    public CartConflictException(Throwable cause) {
        super("购物车已变化或当前状态不可修改，请刷新后重试", cause);
    }
}
