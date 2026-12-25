package com.yuan.mallauth.dto;

import jakarta.validation.constraints.*;

public record MemberCartCouponCheckoutCommand(@NotNull @PositiveOrZero Long requestedPoints,
                                              @NotNull @Positive Long memberCouponId) { }
