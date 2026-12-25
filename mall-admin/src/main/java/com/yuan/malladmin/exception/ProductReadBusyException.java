package com.yuan.malladmin.exception;

public class ProductReadBusyException extends RuntimeException {
    public ProductReadBusyException() {
        super("商品查询繁忙，请稍后重试");
    }
}
