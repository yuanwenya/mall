package com.yuan.mallportal.member.web;

/** Set a desired state; do not toggle blindly on retries. */
public record CartCheckedCommand(Long cartItemId, Integer checked, Long version) {
    public CartCheckedCommand {
        if (cartItemId == null || cartItemId <= 0 || checked == null || (checked != 0 && checked != 1)
                || version == null || version < 0) {
            throw new IllegalArgumentException("购物车编号、勾选状态或版本无效");
        }
    }
}
