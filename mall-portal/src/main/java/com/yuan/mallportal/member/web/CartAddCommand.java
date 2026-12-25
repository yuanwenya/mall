package com.yuan.mallportal.member.web;

/** Public add-to-cart input; quantity is the increment, not the target total. */
public record CartAddCommand(Long skuId, Integer quantity) {
    public CartAddCommand {
        if (skuId == null || skuId <= 0) {
            throw new IllegalArgumentException("SKU编号必须为正整数");
        }
        if (quantity == null || quantity < 1 || quantity > 999) {
            throw new IllegalArgumentException("本次加购数量必须在1到999之间");
        }
    }
}
