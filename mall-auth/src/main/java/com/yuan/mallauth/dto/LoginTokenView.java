package com.yuan.mallauth.dto;

public record LoginTokenView(String tokenName, String tokenHead, String token,
                             long expiresIn, AdminPrincipal principal) { }
