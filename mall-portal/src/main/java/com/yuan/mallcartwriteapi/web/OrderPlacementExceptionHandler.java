package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.web.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes = PublicOrderPlacementController.class)
public class OrderPlacementExceptionHandler {
    @ExceptionHandler(MemberAccessRejectedException.class)
    public ResponseEntity<MemberInternalResponse<Void>> expired(HttpServletRequest r) { return response(401,"会员身份已失效",r); }
    @ExceptionHandler(MemberAddressNotFoundException.class)
    public ResponseEntity<MemberInternalResponse<Void>> missing(HttpServletRequest r) { return response(404,"收货地址不存在",r); }
    @ExceptionHandler({OrderPlacementConflictException.class,OrderStockUnavailableException.class,ConcurrencyFailureException.class})
    public ResponseEntity<MemberInternalResponse<Void>> conflict(HttpServletRequest r) { return response(409,"订单请求或资源状态已变化，请查询订单结果后重试",r); }
    @ExceptionHandler({IllegalArgumentException.class,HttpMessageNotReadableException.class})
    public ResponseEntity<MemberInternalResponse<Void>> invalid(HttpServletRequest r) { return response(400,"下单参数或购买条件不满足",r); }
    @ExceptionHandler({DataAccessResourceFailureException.class,QueryTimeoutException.class})
    public ResponseEntity<MemberInternalResponse<Void>> unavailable(HttpServletRequest r) { return response(503,"依赖服务暂不可用，请保留原请求键核对结果",r); }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<MemberInternalResponse<Void>> failed(HttpServletRequest r) { return response(500,"订单暂不可提交，请保留原请求键核对结果",r); }
    private ResponseEntity<MemberInternalResponse<Void>> response(int code,String message,HttpServletRequest r) {
        return ResponseEntity.status(code).body(new MemberInternalResponse<>(code,message,null,
                (String)r.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
    }
}
