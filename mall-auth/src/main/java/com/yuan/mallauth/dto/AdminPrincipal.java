package com.yuan.mallauth.dto;

public record AdminPrincipal(Long id, String username, String loginType, Long authzVersion) { }
