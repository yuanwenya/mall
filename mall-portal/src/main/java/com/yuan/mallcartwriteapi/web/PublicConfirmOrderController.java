package com.yuan.mallcartwriteapi.web;
import com.yuan.mallportal.member.model.ConfirmOrderView;
import com.yuan.mallportal.member.service.ConfirmOrderService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/order")
public class PublicConfirmOrderController {
    private final MemberSessionReader members;
    private final ConfirmOrderService orders;
    public PublicConfirmOrderController(MemberSessionReader members, ConfirmOrderService orders) {
        this.members = members;
        this.orders = orders;
    }
    @PostMapping("/generateConfirmOrder")
    public MemberInternalResponse<ConfirmOrderView> confirm(@RequestBody ConfirmOrderCommand command, HttpServletRequest request) {
        var result = orders.confirm(members.current(), command);
        return new MemberInternalResponse<>(200, "确认单生成成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
