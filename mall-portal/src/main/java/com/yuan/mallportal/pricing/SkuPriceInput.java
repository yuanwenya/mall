package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** Internal calculation input. Unit price must come from server-side SKU data. */
public record SkuPriceInput(long skuId, BigDecimal unitPrice, int quantity) { }
