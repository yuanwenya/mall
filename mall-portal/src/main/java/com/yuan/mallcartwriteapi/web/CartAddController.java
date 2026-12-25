package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.web.CartAddCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/member/cart/items")
public class CartAddController {
    private final CartAddService cart;

    public CartAddController(CartAddService cart) {
        this.cart = cart;
    }

    @PostMapping
    public MemberInternalResponse<CartItem> add(@RequestBody CartAddInternalCommand command,
                                                 HttpServletRequest request) {
        if (command == null) {
            throw new IllegalArgumentException("加购参数不能为空");
        }
        var input = new CartAddCommand(command.skuId(), command.quantity());
        var result = cart.add(command.identity(), input);
        return new MemberInternalResponse<>(200, "加购成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
