package com.yuan.mallauth.dto;

public record MemberPrincipal(Long id, String username, String loginType, Long authVersion) {
}
