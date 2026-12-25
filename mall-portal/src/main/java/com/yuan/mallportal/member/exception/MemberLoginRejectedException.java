package com.yuan.mallportal.member.exception;

public class MemberLoginRejectedException extends RuntimeException {
    public MemberLoginRejectedException() {
        super("会员账号或密码错误，或账号不可用");
    }
}
