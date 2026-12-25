package com.yuan.mallportal.member.web;

public record MemberInternalResponse<T>(int code, String message, T data, String traceId) {
}
