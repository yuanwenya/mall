package com.yuan.malladmin.exception;

public class AdminSessionInvalidException extends RuntimeException {
    public AdminSessionInvalidException() {
        super("登录状态已失效，请重新登录");
    }
}
