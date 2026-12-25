package com.yuan.mallauth.dto;

public record MemberInternalCartCouponCheckoutCommand(MemberPrincipal identity, Long requestedPoints, Long memberCouponId) { }
