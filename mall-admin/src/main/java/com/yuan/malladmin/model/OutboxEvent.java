package com.yuan.malladmin.model;

// 本节仅需插入事件的字段；领取/重试状态在后续处理器中读取。
public record OutboxEvent(
        String eventId,
        String producer,
        String aggregateType,
        Long aggregateId,
        long aggregateVersion,
        String eventType,
        String payload) {
}
