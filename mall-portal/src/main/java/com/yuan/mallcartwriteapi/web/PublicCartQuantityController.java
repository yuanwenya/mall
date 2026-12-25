package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartQuantityChange;
import com.yuan.mallportal.member.service.CartQuantityService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart/items")
public class PublicCartQuantityController {
    private final MemberSessionReader members;
    private final CartQuantityService quantities;

    public PublicCartQuantityController(MemberSessionReader members, CartQuantityService quantities) {
        this.members = members;
        this.quantities = quantities;
    }

    @PatchMapping("/{id}/quantity")
    public MemberInternalResponse<CartQuantityChange> change(@PathVariable("id") long id,
            @RequestBody PublicCartQuantityCommand command, HttpServletRequest request) {
        var result = quantities.change(members.current(), id, command.quantity(), command.version());
        return new MemberInternalResponse<>(200, "修改成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
