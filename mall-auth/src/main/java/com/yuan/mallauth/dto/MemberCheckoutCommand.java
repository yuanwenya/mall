package com.yuan.mallauth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** Public request: identity, balance, price and total are deliberately absent. */
public record MemberCheckoutCommand(
        @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid Item> items,
        @NotNull @PositiveOrZero Long requestedPoints) {
    public record Item(@NotNull @Positive Long skuId, @NotNull @Min(1) @Max(999) Integer quantity) { }
}
