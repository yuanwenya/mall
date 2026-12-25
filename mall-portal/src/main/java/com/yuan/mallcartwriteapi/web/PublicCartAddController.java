package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartAddCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart/items")
public class PublicCartAddController {
    private final MemberSessionReader members;
    private final CartAddService cart;

    public PublicCartAddController(MemberSessionReader members, CartAddService cart) {
        this.members = members;
        this.cart = cart;
    }

    @PostMapping
    public MemberInternalResponse<CartItem> add(@RequestBody CartAddCommand command,
                                                 HttpServletRequest request) {
        var identity = members.current();
        var result = cart.add(identity, command);
        return new MemberInternalResponse<>(200, "加购成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
