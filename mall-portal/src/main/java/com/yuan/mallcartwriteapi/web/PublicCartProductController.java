package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.CartProductView;
import com.yuan.mallportal.member.service.CartProductService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
public class PublicCartProductController {
    private final MemberSessionReader members;
    private final CartProductService products;

    public PublicCartProductController(MemberSessionReader members, CartProductService products) {
        this.members = members;
        this.products = products;
    }

    @GetMapping("/getProduct/{productId}")
    public MemberInternalResponse<CartProductView> getCartProduct(@PathVariable("productId") long productId,
                                                                  HttpServletRequest request) {
        var result = products.getCartProduct(members.current(), productId);
        return new MemberInternalResponse<>(200, "查询成功", result,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
