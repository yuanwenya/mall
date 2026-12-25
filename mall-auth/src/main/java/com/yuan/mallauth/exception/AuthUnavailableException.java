package com.yuan.mallauth.exception;

public class AuthUnavailableException extends RuntimeException {
    public AuthUnavailableException() { super("登录服务暂不可用，请稍后重试"); }
}
