package com.yuan.mallportal.member.exception;

/** The order transaction must roll back; this is not a successful partial reservation. */
public class OrderStockUnavailableException extends RuntimeException {
    public OrderStockUnavailableException() {
        super("商品不可购买、可用库存不足或库存状态已变化");
    }
}
