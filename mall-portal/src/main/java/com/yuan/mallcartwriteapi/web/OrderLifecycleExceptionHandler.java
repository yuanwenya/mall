package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.web.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
@RestControllerAdvice(assignableTypes={OrderLifecycleController.class,PaymentController.class})
public class OrderLifecycleExceptionHandler {
 @ExceptionHandler(MemberAccessRejectedException.class)public ResponseEntity<?> expired(HttpServletRequest r){return response(401,"会员身份无效",r);}
 @ExceptionHandler(OrderNotFoundException.class)public ResponseEntity<?> missing(HttpServletRequest r){return response(404,"订单不存在",r);}
 @ExceptionHandler(SecurityException.class)public ResponseEntity<?> forbidden(HttpServletRequest r){return response(403,"支付来源或签名无效",r);}
 @ExceptionHandler({OrderPlacementConflictException.class,DuplicateKeyException.class,ConcurrencyFailureException.class})
 public ResponseEntity<?> conflict(HttpServletRequest r){return response(409,"订单状态或支付事实冲突",r);}
 @ExceptionHandler({IllegalArgumentException.class,HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,MissingServletRequestParameterException.class,MissingRequestHeaderException.class})
 public ResponseEntity<?> invalid(HttpServletRequest r){return response(400,"订单或支付参数无效",r);}
 @ExceptionHandler({PaymentQueryException.class,DataAccessResourceFailureException.class,QueryTimeoutException.class})
 public ResponseEntity<?> unavailable(HttpServletRequest r){return response(503,"依赖暂不可用，结果可能未知，请查询核对",r);}
 @ExceptionHandler(Exception.class)public ResponseEntity<?> failure(HttpServletRequest r){return response(500,"订单处理失败，请查询核对",r);}
 private ResponseEntity<?> response(int code,String message,HttpServletRequest r){
  return ResponseEntity.status(code).body(new MemberInternalResponse<>(code,message,null,(String)r.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE)));
 }
}
