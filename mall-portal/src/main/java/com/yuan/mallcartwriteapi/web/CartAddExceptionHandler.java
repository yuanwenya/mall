package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes = CartAddController.class)
public class CartAddExceptionHandler {
    @ExceptionHandler(MemberAccessRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> expired(HttpServletRequest request) {
        return response(401, "会员身份无效或已失效", request);
    }

    @ExceptionHandler(CartConflictException.class)
    public ResponseEntity<MemberInternalResponse<Void>> conflict(HttpServletRequest request) {
        return response(409, "商品不可加购或购物车状态已变化，请刷新后重试", request);
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<MemberInternalResponse<Void>> invalid(HttpServletRequest request) {
        return response(400, "SKU编号或加购数量无效", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<MemberInternalResponse<Void>> failed(HttpServletRequest request) {
        return response(500, "购物车加购暂不可用", request);
    }

    private ResponseEntity<MemberInternalResponse<Void>> response(int code, String message,
                                                                  HttpServletRequest request) {
        return ResponseEntity.status(code).body(new MemberInternalResponse<>(code, message, null,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
    }
}
