package com.yuan.mallauth.exception;

import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.common.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class AuthExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(AuthExceptionHandler.class);

    @ExceptionHandler(CouponQueryRejectedException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> couponQueryRejected(CouponQueryRejectedException ex) {
        return new ApiResponse<>(400, ex.getMessage(), null);
    }

    @ExceptionHandler(CheckoutRejectedException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> checkoutRejected(CheckoutRejectedException ex) {
        return new ApiResponse<>(400, ex.getMessage(), null);
    }

    @ExceptionHandler(LoginRejectedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> rejected(LoginRejectedException ex) {
        return new ApiResponse<>(401, ex.getMessage(), null);
    }

    @ExceptionHandler(NotLoginException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> notLogin(NotLoginException ex) {
        return new ApiResponse<>(401, "暂未登录或Token已过期", null);
    }

    @ExceptionHandler(AuthUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiResponse<Void> unavailable(AuthUnavailableException ex) {
        return new ApiResponse<>(503, ex.getMessage(), null);
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiResponse<Void> sessionStoreFailure(DataAccessException ex) {
        log.error("登录会话存储访问失败，异常类型={}", ex.getClass().getSimpleName());
        return new ApiResponse<>(503, "登录会话存储暂不可用", null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> invalid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage()).filter(java.util.Objects::nonNull)
                .findFirst().orElse("请求参数不合法");
        return new ApiResponse<>(400, message, null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> malformed(HttpMessageNotReadableException ex) {
        return new ApiResponse<>(400, "请求JSON格式或字段类型错误", null);
    }
}
