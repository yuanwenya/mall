package com.yuan.mallauth.dto;

public record MemberInternalCartCheckoutCommand(MemberPrincipal identity, Long requestedPoints) { }
