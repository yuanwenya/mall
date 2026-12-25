package com.yuan.mallportal.member.web;

/** Moves the entire current cart row quantity; price and member identity are server-owned. */
public record CartSkuChangeCommand(Long cartItemId, Long skuId, Long version) {
    public CartSkuChangeCommand {
        if (cartItemId == null || cartItemId <= 0 || skuId == null || skuId <= 0
                || version == null || version < 0) {
            throw new IllegalArgumentException("购物车编号、目标SKU或版本无效");
        }
    }
}
