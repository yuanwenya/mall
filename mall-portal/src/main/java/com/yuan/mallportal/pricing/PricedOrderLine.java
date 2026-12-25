package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

public record PricedOrderLine(long skuId, BigDecimal unitPrice,
                             int quantity, BigDecimal lineAmount) { }
