package com.yuan.malladmin.exception;

import cn.dev33.satoken.exception.NotLoginException;

import java.util.Objects;

import com.yuan.malladmin.common.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ProductReadBusyException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiResponse<Void> handleProductReadBusy(ProductReadBusyException ex) {
        return new ApiResponse<>(503, ex.getMessage(), null);
    }

    @ExceptionHandler(NotLoginException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleNotLogin(NotLoginException ex) {
        return new ApiResponse<>(401, "暂未登录或Token已过期", null);
    }

    @ExceptionHandler(AdminSessionInvalidException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleInvalidSession(AdminSessionInvalidException ex) {
        return new ApiResponse<>(401, ex.getMessage(), null);
    }

    @ExceptionHandler(PermissionDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResponse<Void> handlePermissionDenied(PermissionDeniedException ex) {
        return new ApiResponse<>(403, ex.getMessage(), null);
    }

    @ExceptionHandler(AccessCheckUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiResponse<Void> handleAccessUnavailable(AccessCheckUnavailableException ex) {
        return new ApiResponse<>(503, ex.getMessage(), null);
    }

    @ExceptionHandler(AuthenticationFailedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleAuthenticationFailed(AuthenticationFailedException ex) {
        return new ApiResponse<>(401, ex.getMessage(), null);
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleInternalState(IllegalStateException ex) {
        log.error("业务处理内部状态异常", ex);
        return new ApiResponse<>(500, "服务器内部错误，请稍后重试", null);
    }

    @ExceptionHandler(InvalidRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleInvalidRequest(
            InvalidRequestException ex) {

        return new ApiResponse<>(400, ex.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex) {

        return new ApiResponse<>(400, ex.getName() + "参数格式错误", null);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodValidation(
            HandlerMethodValidationException ex) {

        String message = ex.isForReturnValue()
                ? "返回数据校验失败"
                : ex.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("请求参数校验失败");

        return ResponseEntity.status(ex.getStatusCode())
                .body(new ApiResponse<>(
                        ex.getStatusCode().value(), message, null));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleDtoValidation(
            MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.isBindingFailure()
                        ? error.getField() + "参数格式错误"
                        : error.getDefaultMessage())
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("请求参数校验失败");

        return new ApiResponse<>(400, message, null);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiResponse<Void> handleNotFound(ResourceNotFoundException ex) {
        return new ApiResponse<>(404, ex.getMessage(), null);
    }
    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiResponse<Void> handleDuplicate(DuplicateKeyException ex) {
        return new ApiResponse<>(409, "唯一字段冲突，请检查SKU编码等字段", null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return new ApiResponse<>(400, "请求JSON格式或字段类型错误", null);
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiResponse<Void> handleConflict(ConflictException ex) {
        return new ApiResponse<>(409, ex.getMessage(), null);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleMissingParameter(
            MissingServletRequestParameterException ex) {

        return new ApiResponse<>(
                400, ex.getParameterName() + "参数不能为空", null);
    }
}
