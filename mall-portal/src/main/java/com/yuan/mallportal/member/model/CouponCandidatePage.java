package com.yuan.mallportal.member.model;
import java.util.List;
/** Filtered candidates in an OWNED-coupon page; totalOwned is not a usable-coupon count. */
public record CouponCandidatePage(List<MemberCouponListItem> items, long totalOwned, int pageNum, int pageSize) {
    public CouponCandidatePage { items = List.copyOf(items); }
}
