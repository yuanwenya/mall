package com.yuan.mallportal.messaging;
import java.time.LocalDateTime;
public record OutboxMessage(long id,String eventId,long aggregateId,long aggregateVersion,
 String eventType,String payload,int attempts,LocalDateTime createdAt,
 LocalDateTime orderExpireAt,String attemptId,String traceId) {
 public OutboxMessage(long id,String eventId,long aggregateId,long aggregateVersion,String eventType,String payload,
   int attempts,LocalDateTime createdAt,LocalDateTime orderExpireAt,String attemptId) {
  this(id,eventId,aggregateId,aggregateVersion,eventType,payload,attempts,createdAt,orderExpireAt,attemptId,null);
 }
}

