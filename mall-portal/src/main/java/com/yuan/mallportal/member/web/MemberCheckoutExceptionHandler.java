package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {MemberInternalCheckoutController.class,
        com.yuan.mallcartwriteapi.web.PublicConfirmOrderController.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MemberCheckoutExceptionHandler {
    @ExceptionHandler(MemberAccessRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> expired(HttpServletRequest request) {
        return response(401, "会员身份无效或已失效", request);
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<MemberInternalResponse<Void>> invalid(HttpServletRequest request) {
        return response(400, "报价参数或购买条件不满足", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<MemberInternalResponse<Void>> failed(HttpServletRequest request) {
        return response(500, "会员报价暂不可用", request);
    }

    private ResponseEntity<MemberInternalResponse<Void>> response(int code, String message, HttpServletRequest request) {
        return ResponseEntity.status(code).body(new MemberInternalResponse<>(code, message, null,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
    }
}
