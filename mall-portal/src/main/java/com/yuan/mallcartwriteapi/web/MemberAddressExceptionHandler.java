package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.exception.MemberAddressNotFoundException;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = {PublicMemberAddressController.class, PublicMemberAddressAddController.class,
        PublicMemberAddressChangeController.class})
public class MemberAddressExceptionHandler {
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<MemberInternalResponse<Void>> conflict(HttpServletRequest request) {
        return response(409, "地址正在被修改，请刷新后重试", request);
    }

    @ExceptionHandler(MemberAccessRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> unauthorized(HttpServletRequest request) {
        return response(401, "会员未登录或身份已失效，请重新登录", request);
    }

    @ExceptionHandler(MemberAddressNotFoundException.class)
    public ResponseEntity<MemberInternalResponse<Void>> missing(HttpServletRequest request) {
        return response(404, "收货地址不存在", request);
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class})
    public ResponseEntity<MemberInternalResponse<Void>> invalid(HttpServletRequest request) {
        return response(400, "收货地址请求参数无效", request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, QueryTimeoutException.class})
    public ResponseEntity<MemberInternalResponse<Void>> unavailable(HttpServletRequest request) {
        return response(503, "会话或数据库暂不可用，请稍后重试", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<MemberInternalResponse<Void>> failed(HttpServletRequest request) {
        return response(500, "收货地址操作暂不可用", request);
    }

    private ResponseEntity<MemberInternalResponse<Void>> response(int code, String message, HttpServletRequest request) {
        return ResponseEntity.status(code).body(new MemberInternalResponse<>(code, message, null,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
    }
}
