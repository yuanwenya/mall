package com.yuan.mallportal.messaging;
import java.time.LocalDateTime;
public record OrderEvent(int schemaVersion,String eventId,long aggregateId,long aggregateVersion,
 String eventType,LocalDateTime occurredAt,long orderId,LocalDateTime expireAtUtc) {}

