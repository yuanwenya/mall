package com.yuan.mallportal.member.exception;

public class CartProductUnavailableException extends RuntimeException {
    public CartProductUnavailableException() { super("商品不存在或当前不可选购"); }
}
