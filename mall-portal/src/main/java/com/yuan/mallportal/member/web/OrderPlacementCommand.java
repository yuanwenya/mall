package com.yuan.mallportal.member.web;

/** The key binds the first successfully committed checked-cart selection. No client prices or member ID. */
public record OrderPlacementCommand(String requestKey, Long addressId, Long memberCouponId, Long requestedPoints) {
    public OrderPlacementCommand {
        requestKey = requestKey == null ? null : requestKey.trim();
        if (requestKey == null || !requestKey.matches("[A-Za-z0-9_-]{8,64}") || addressId == null || addressId <= 0
                || (memberCouponId != null && memberCouponId <= 0) || requestedPoints == null || requestedPoints < 0) {
            throw new IllegalArgumentException("订单请求键、地址、券或积分参数无效");
        }
    }
}
