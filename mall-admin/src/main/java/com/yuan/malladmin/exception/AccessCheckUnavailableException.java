package com.yuan.malladmin.exception;

public class AccessCheckUnavailableException extends RuntimeException {
    public AccessCheckUnavailableException() {
        super("身份或权限核验暂不可用，请稍后重试");
    }
}
