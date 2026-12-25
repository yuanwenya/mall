package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

public record DiscountShare(long skuId, BigDecimal basisAmount,
                            BigDecimal discountAmount, BigDecimal payableAmount) {
}
