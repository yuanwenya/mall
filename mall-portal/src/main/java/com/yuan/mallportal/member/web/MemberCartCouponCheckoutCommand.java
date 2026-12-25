package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;

public record MemberCartCouponCheckoutCommand(MemberIdentity identity, Long requestedPoints, Long memberCouponId) { }
