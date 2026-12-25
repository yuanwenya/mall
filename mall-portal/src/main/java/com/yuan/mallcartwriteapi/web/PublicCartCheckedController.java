package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.service.CartCheckedService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.CartCheckedCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
public class PublicCartCheckedController {
    private final MemberSessionReader members;
    private final CartCheckedService cart;

    public PublicCartCheckedController(MemberSessionReader members, CartCheckedService cart) {
        this.members = members;
        this.cart = cart;
    }

    @PostMapping("/update/checked")
    public MemberInternalResponse<CartItem> change(@RequestBody CartCheckedCommand command,
                                                   HttpServletRequest request) {
        var result = cart.change(members.current(), command);
        return new MemberInternalResponse<>(200, "勾选状态修改成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
