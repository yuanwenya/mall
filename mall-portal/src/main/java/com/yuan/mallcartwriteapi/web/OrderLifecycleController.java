package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.model.OrderPlacementView;
import com.yuan.mallportal.member.session.MemberSessionReader;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/order")
public class OrderLifecycleController {
 private final MemberSessionReader members;private final OrderCancelTxService cancel;private final OrderReadService read;
 public OrderLifecycleController(MemberSessionReader m,OrderCancelTxService c,OrderReadService r){members=m;cancel=c;read=r;}
 @PostMapping("/cancelUserOrder")
 public LifecycleResult cancel(@RequestParam("orderId")long id){return cancel.cancel(members.current(),id);}
 @GetMapping("/detail/{id}")
 public OrderPlacementView detail(@PathVariable("id")long id){
  var row=read.owned(members.current(),id);return new OrderPlacementView(row.id(),row.orderSn(),row.status(),row.payAmount(),row.expireAt());
 }
}
