package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

public record CouponCheckoutLine(long skuId, BigDecimal promotionPayableAmount,
                                  BigDecimal couponAmount, BigDecimal payableAmount) {
}
