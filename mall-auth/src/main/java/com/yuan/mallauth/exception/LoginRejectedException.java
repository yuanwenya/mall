package com.yuan.mallauth.exception;

public class LoginRejectedException extends RuntimeException {
    public LoginRejectedException() { super("用户名或密码错误"); }
}
