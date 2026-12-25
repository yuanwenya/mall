package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.service.CartRemoveService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
public class PublicCartRemoveController {
    private final MemberSessionReader members;
    private final CartRemoveService cart;

    public PublicCartRemoveController(MemberSessionReader members, CartRemoveService cart) {
        this.members = members;
        this.cart = cart;
    }

    @PostMapping("/delete")
    public MemberInternalResponse<Integer> delete(@RequestParam("ids") List<Long> ids,
                                                    HttpServletRequest request) {
        int count = cart.delete(members.current(), ids);
        return response(count, request);
    }

    @PostMapping("/clear")
    public MemberInternalResponse<Integer> clear(HttpServletRequest request) {
        int count = cart.clear(members.current());
        return response(count, request);
    }

    private MemberInternalResponse<Integer> response(int count, HttpServletRequest request) {
        return new MemberInternalResponse<>(200, "操作成功", count,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
