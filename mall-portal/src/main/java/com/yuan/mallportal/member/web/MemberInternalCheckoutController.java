package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.service.MemberCheckoutService;
import com.yuan.mallportal.pricing.CheckoutQuote;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/member/checkout")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MemberInternalCheckoutController {
    private final MemberCheckoutService checkout;

    public MemberInternalCheckoutController(MemberCheckoutService checkout) { this.checkout = checkout; }

    @PostMapping("/quote-without-coupon")
    public MemberInternalResponse<CheckoutQuote> quoteWithoutCoupon(@RequestBody MemberCheckoutCommand command,
                                                                   HttpServletRequest request) {
        var quote = checkout.quoteWithoutCoupon(command.identity(), command.items(), command.requestedPoints());
        return new MemberInternalResponse<>(200, "报价成功", quote,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }

    @PostMapping("/quote-with-coupon")
    public MemberInternalResponse<CheckoutQuote> quoteWithCoupon(@RequestBody MemberCouponCheckoutCommand command,
                                                                HttpServletRequest request) {
        var quote = checkout.quoteWithCoupon(command.identity(), command.items(), command.requestedPoints(),
                command.memberCouponId());
        return new MemberInternalResponse<>(200, "报价成功", quote,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }

    @PostMapping("/cart/quote-without-coupon")
    public MemberInternalResponse<CheckoutQuote> quoteCartWithoutCoupon(@RequestBody MemberCartCheckoutCommand command,
                                                                       HttpServletRequest request) {
        var quote = checkout.quoteCartWithoutCoupon(command.identity(), command.requestedPoints());
        return new MemberInternalResponse<>(200, "报价成功", quote,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }

    @PostMapping("/cart/quote-with-coupon")
    public MemberInternalResponse<CheckoutQuote> quoteCartWithCoupon(@RequestBody MemberCartCouponCheckoutCommand command,
                                                                    HttpServletRequest request) {
        var quote = checkout.quoteCartWithCoupon(command.identity(), command.requestedPoints(), command.memberCouponId());
        return new MemberInternalResponse<>(200, "报价成功", quote,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
