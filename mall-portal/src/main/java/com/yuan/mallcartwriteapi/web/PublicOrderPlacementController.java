package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.member.model.OrderPlacementView;
import com.yuan.mallportal.member.service.OrderPlacementFacade;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/order")
public class PublicOrderPlacementController {
    private final MemberSessionReader members;
    private final OrderPlacementFacade orders;
    public PublicOrderPlacementController(MemberSessionReader members, OrderPlacementFacade orders) {
        this.members=members; this.orders=orders;
    }
    @PostMapping("/generateOrder")
    public MemberInternalResponse<OrderPlacementView> place(@RequestBody OrderPlacementCommand command, HttpServletRequest request) {
        var result = orders.place(members.current(), command);
        return new MemberInternalResponse<>(200, "订单提交成功", result,
                (String)request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
