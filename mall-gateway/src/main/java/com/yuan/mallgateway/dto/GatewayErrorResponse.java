package com.yuan.mallgateway.dto;

public record GatewayErrorResponse(int code, String message, Object data) { }
