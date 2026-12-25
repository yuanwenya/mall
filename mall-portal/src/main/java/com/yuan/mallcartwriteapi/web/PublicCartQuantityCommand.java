package com.yuan.mallcartwriteapi.web;

/** Absolute quantity; member identity is read from the authenticated session. */
public record PublicCartQuantityCommand(Integer quantity, Long version) {
    public PublicCartQuantityCommand {
        if (quantity == null || quantity < 1 || quantity > 999
                || version == null || version < 0 || version == Long.MAX_VALUE) {
            throw new IllegalArgumentException("购物车数量或版本参数无效");
        }
    }
}
