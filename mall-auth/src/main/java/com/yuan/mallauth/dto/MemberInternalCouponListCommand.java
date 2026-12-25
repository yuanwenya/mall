package com.yuan.mallauth.dto;

public record MemberInternalCouponListCommand(MemberPrincipal identity, int pageNum, int pageSize) { }
