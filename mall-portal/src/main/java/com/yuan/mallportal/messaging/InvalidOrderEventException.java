package com.yuan.mallportal.messaging;
public class InvalidOrderEventException extends RuntimeException {
 public InvalidOrderEventException(){super("Unsupported or conflicting order event");}
}

