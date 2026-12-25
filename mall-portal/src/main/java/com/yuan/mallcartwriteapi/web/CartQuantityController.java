package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartQuantityChange;
import com.yuan.mallportal.member.service.CartQuantityService;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/member/cart/items")
public class CartQuantityController {
    private final CartQuantityService quantities;
    public CartQuantityController(CartQuantityService quantities) { this.quantities = quantities; }

    @PatchMapping("/{id}/quantity")
    public MemberInternalResponse<CartQuantityChange> change(@PathVariable("id") long id,
            @RequestBody CartQuantityCommand command, HttpServletRequest request) {
        if (command.quantity() == null || command.version() == null) {
            throw new IllegalArgumentException("数量和购物车版本不能为空");
        }
        var result = quantities.change(command.identity(), id, command.quantity(), command.version());
        return new MemberInternalResponse<>(200, "修改成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
