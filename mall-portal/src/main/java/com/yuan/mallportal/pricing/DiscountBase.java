package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** Server-selected eligible line amount after earlier promotion stages. */
public record DiscountBase(long skuId, BigDecimal amount) {
}
