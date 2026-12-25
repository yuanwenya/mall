package com.yuan.mallportal.member.exception;

public class MemberRegistrationRejectedException extends RuntimeException {
    public MemberRegistrationRejectedException(Throwable cause) {
        super("用户名已存在", cause);
    }
}
