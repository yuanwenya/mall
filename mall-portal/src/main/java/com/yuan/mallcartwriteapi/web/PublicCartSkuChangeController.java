package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.service.CartSkuChangeService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartSkuChangeCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
public class PublicCartSkuChangeController {
    private final MemberSessionReader members;
    private final CartSkuChangeService cart;

    public PublicCartSkuChangeController(MemberSessionReader members, CartSkuChangeService cart) {
        this.members = members;
        this.cart = cart;
    }

    @PostMapping("/update/attr")
    public MemberInternalResponse<CartItem> change(@RequestBody CartSkuChangeCommand command,
                                                    HttpServletRequest request) {
        var result = cart.change(members.current(), command);
        return new MemberInternalResponse<>(200, "规格修改成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
