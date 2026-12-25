package com.yuan.mallportal.member.exception;

public class MemberAccessRejectedException extends RuntimeException {
    public MemberAccessRejectedException() {
        super("会员身份无效或已失效");
    }
}
