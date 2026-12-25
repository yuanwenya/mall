package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.service.CartListService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
public class PublicCartListController {
    private final MemberSessionReader members;
    private final CartListService cart;

    public PublicCartListController(MemberSessionReader members, CartListService cart) {
        this.members = members;
        this.cart = cart;
    }

    @GetMapping("/list")
    public MemberInternalResponse<List<CartItem>> list(HttpServletRequest request) {
        var result = cart.list(members.current());
        return new MemberInternalResponse<>(200, "查询成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
