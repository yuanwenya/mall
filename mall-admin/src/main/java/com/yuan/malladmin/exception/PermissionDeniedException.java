package com.yuan.malladmin.exception;

public class PermissionDeniedException extends RuntimeException {
    public PermissionDeniedException() {
        super("无权执行此操作");
    }
}
