package com.yuan.mallportal.pricing;

/** Internal snapshot of one claimed coupon, not a client request DTO. */
public record MemberCoupon(long id, long memberId, long couponId, State state) {
    public enum State { AVAILABLE, HELD, USED }

    public MemberCoupon {
        if (id <= 0 || memberId <= 0 || couponId <= 0 || state == null) {
            throw new IllegalArgumentException("会员领取券记录无效");
        }
    }

    public void requireOwnedAndAvailable(long currentMemberId) {
        if (currentMemberId <= 0) {
            throw new IllegalArgumentException("当前会员身份无效");
        }
        if (memberId != currentMemberId) {
            throw new IllegalArgumentException("不能使用其他会员的券");
        }
        if (state != State.AVAILABLE) {
            throw new IllegalArgumentException("券已被占用或使用");
        }
    }
}
