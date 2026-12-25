package com.yuan.malladmin.common;

import org.slf4j.MDC;

public class ApiResponse<T> {
    private final int code;
    private final String message;
    private final T data;
    private final String traceId;

    public ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = MDC.get("traceId");
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public String getTraceId() {
        return traceId;
    }
}
