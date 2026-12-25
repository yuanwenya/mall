package com.yuan.mallportal.member.model;
import java.math.BigDecimal;
import java.util.List;
public record OrderSnapshot(List<OrderItemDraft> items, BigDecimal totalAmount, BigDecimal promotionAmount,
                            BigDecimal couponAmount, BigDecimal integrationAmount, BigDecimal freightAmount,
                            BigDecimal payAmount, long usedPoints) {
    public OrderSnapshot { items = List.copyOf(items); }
}
