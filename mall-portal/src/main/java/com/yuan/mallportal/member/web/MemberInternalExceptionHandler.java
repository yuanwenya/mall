package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.exception.MemberLoginRejectedException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = MemberInternalAccountController.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MemberInternalExceptionHandler {
    @ExceptionHandler(MemberAccessRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> expired(HttpServletRequest request) {
        return response(401, "会员身份无效或已失效", request);
    }
    @ExceptionHandler(MemberLoginRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> rejected(HttpServletRequest request) {
        return response(401, "用户名或密码错误，或账号不可用", request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<MemberInternalResponse<Void>> invalidBody(HttpServletRequest request) {
        return response(400, "请求正文格式无效", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<MemberInternalResponse<Void>> failed(HttpServletRequest request) {
        return response(500, "会员账号核验暂不可用", request);
    }

    private ResponseEntity<MemberInternalResponse<Void>> response(int code, String message, HttpServletRequest request) {
        return ResponseEntity.status(code).body(new MemberInternalResponse<>(code, message, null,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
    }
}
