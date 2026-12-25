package com.yuan.mallportal.member.web;
public record ConfirmOrderCommand(Long requestedPoints, Long memberCouponId, Integer couponPageNum, Integer couponPageSize) {
    public ConfirmOrderCommand(Long requestedPoints, Long memberCouponId) {
        this(requestedPoints, memberCouponId, 1, 20);
    }
    public ConfirmOrderCommand {
        if (requestedPoints == null || requestedPoints < 0 || (memberCouponId != null && memberCouponId <= 0))
            throw new IllegalArgumentException("积分数量或会员券编号无效");
        couponPageNum = couponPageNum == null ? 1 : couponPageNum;
        couponPageSize = couponPageSize == null ? 20 : couponPageSize;
        if (couponPageNum < 1 || couponPageSize < 1 || couponPageSize > 100)
            throw new IllegalArgumentException("候选券分页参数无效");
    }
}
