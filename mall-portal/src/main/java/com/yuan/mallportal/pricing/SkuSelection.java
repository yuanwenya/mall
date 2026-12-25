package com.yuan.mallportal.pricing;

/** SKU and quantity selected for checkout; deliberately contains no client price. */
public record SkuSelection(long skuId, int quantity) { }
