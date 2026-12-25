package com.yuan.mallauth.dto;

public record MemberLoginTokenView(String tokenName, String tokenHead, String token,
                                    long expiresIn, MemberPrincipal principal) {
}
