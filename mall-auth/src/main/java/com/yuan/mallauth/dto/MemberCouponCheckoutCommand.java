package com.yuan.mallauth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import com.yuan.mallauth.dto.MemberCheckoutCommand.Item;

/** Public input: coupon selection is a claim ID, not a client-defined discount. */
public record MemberCouponCheckoutCommand(
        @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid Item> items,
        @NotNull @PositiveOrZero Long requestedPoints,
        @NotNull @Positive Long memberCouponId) { }
