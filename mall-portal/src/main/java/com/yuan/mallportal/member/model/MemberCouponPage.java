package com.yuan.mallportal.member.model;

import java.util.List;

public record MemberCouponPage(List<MemberCouponListItem> items, long total, int pageNum, int pageSize) {
    public MemberCouponPage { items = List.copyOf(items); }
}
