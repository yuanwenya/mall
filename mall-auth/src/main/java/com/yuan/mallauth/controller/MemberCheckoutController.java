package com.yuan.mallauth.controller;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberCheckoutCommand;
import com.yuan.mallauth.dto.MemberCouponCheckoutCommand;
import com.yuan.mallauth.dto.MemberCheckoutQuoteView;
import com.yuan.mallauth.dto.MemberCartCheckoutCommand;
import com.yuan.mallauth.dto.MemberCartCouponCheckoutCommand;
import com.yuan.mallauth.service.MemberCheckoutService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/member/checkout")
public class MemberCheckoutController {
    private final MemberCheckoutService checkout;
    public MemberCheckoutController(MemberCheckoutService checkout) { this.checkout = checkout; }

    @PostMapping("/quote-without-coupon")
    public ApiResponse<MemberCheckoutQuoteView> quoteWithoutCoupon(@Valid @RequestBody MemberCheckoutCommand command) {
        return new ApiResponse<>(200, "报价成功", checkout.quoteWithoutCoupon(command));
    }

    @PostMapping("/quote-with-coupon")
    public ApiResponse<MemberCheckoutQuoteView> quoteWithCoupon(@Valid @RequestBody MemberCouponCheckoutCommand command) {
        return new ApiResponse<>(200, "报价成功", checkout.quoteWithCoupon(command));
    }

    @PostMapping("/cart/quote-without-coupon")
    public ApiResponse<MemberCheckoutQuoteView> quoteCartWithoutCoupon(@Valid @RequestBody MemberCartCheckoutCommand command) {
        return new ApiResponse<>(200, "报价成功", checkout.quoteCartWithoutCoupon(command));
    }

    @PostMapping("/cart/quote-with-coupon")
    public ApiResponse<MemberCheckoutQuoteView> quoteCartWithCoupon(@Valid @RequestBody MemberCartCouponCheckoutCommand command) {
        return new ApiResponse<>(200, "报价成功", checkout.quoteCartWithCoupon(command));
    }
}
