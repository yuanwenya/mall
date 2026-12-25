package com.yuan.mallportal.pricing;

import java.math.BigDecimal;

/** Current sellable SKU data read from the server database, not a client quote. */
public record SkuQuote(long skuId, BigDecimal unitPrice, int availableStock) { }
