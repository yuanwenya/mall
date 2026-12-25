package com.yuan.mallauth.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Public cart quote: selected items come from portal's stored cart. */
public record MemberCartCheckoutCommand(@NotNull @PositiveOrZero Long requestedPoints) { }
