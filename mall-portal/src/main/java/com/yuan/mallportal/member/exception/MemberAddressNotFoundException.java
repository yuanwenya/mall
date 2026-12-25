package com.yuan.mallportal.member.exception;

public class MemberAddressNotFoundException extends RuntimeException {
    public MemberAddressNotFoundException() { super("收货地址不存在"); }
}
