package com.yuan.mallauth.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Public pagination only; omitted fields use server defaults. */
public record MemberCouponListQuery(@Min(1) Integer pageNum, @Min(1) @Max(100) Integer pageSize) { }
