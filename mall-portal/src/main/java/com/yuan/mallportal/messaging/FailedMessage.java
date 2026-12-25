package com.yuan.mallportal.messaging;
public record FailedMessage(String key,String consumer,byte[] body,int attempts,String token) {}

