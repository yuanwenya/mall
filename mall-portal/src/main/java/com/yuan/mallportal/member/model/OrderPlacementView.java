package com.yuan.mallportal.member.model;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderPlacementView(long orderId, String orderSn, int status, BigDecimal payAmount, LocalDateTime expireAtUtc) {
    public static OrderPlacementView from(PlacedOrderRow row) {
        return new OrderPlacementView(row.id(), row.orderSn(), row.status(), row.payAmount(), row.expireAt());
    }
}
