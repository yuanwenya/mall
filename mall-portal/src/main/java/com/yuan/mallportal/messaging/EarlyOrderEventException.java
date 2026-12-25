package com.yuan.mallportal.messaging;
import java.time.LocalDateTime;
public class EarlyOrderEventException extends RuntimeException {
 private final LocalDateTime retryAt;
 public EarlyOrderEventException(LocalDateTime time){super("Order not due");retryAt=time;}
 public LocalDateTime retryAt(){return retryAt;}
}

