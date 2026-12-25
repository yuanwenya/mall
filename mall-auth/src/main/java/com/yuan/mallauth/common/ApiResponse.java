package com.yuan.mallauth.common;

import org.slf4j.MDC;

public class ApiResponse<T> {
    private int code;
    private String message;
    private T data;
    private String traceId;

    // Feign/Jackson解码admin响应需要无参构造和setter。
    public ApiResponse() { }

    public ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = MDC.get("traceId");
    }

    public int getCode() { return code; }
    public void setCode(int code) { this.code = code; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
}
