package com.yuan.mallportal.member.model;
import java.math.BigDecimal;
/** Amounts are whole-line totals; payAmount excludes order freight. */
public record OrderItemDraft(long productId, long skuId, String productName, String skuCode, String specJson,
                             BigDecimal unitPrice, int quantity, BigDecimal originalAmount,
                             BigDecimal promotionAmount, BigDecimal couponAmount,
                             BigDecimal integrationAmount, BigDecimal payAmount) { }
