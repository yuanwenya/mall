package com.yuan.mallportal.member.model;
import java.math.BigDecimal;
public record OrderSkuSnapshot(long skuId, long productId, String productName, String skuCode,
                               String specJson, BigDecimal unitPrice) { }
