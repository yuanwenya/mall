package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "mall-portal", contextId = "memberCartCheckoutClient",
        url = "${mall.clients.portal-url:}", configuration = InternalAccountClientConfig.class)
public interface MemberCartCheckoutClient {
    @PostMapping("/internal/member/checkout/cart/quote-without-coupon")
    ApiResponse<MemberCheckoutQuoteView> quoteWithoutCoupon(@RequestBody MemberInternalCartCheckoutCommand command);

    @PostMapping("/internal/member/checkout/cart/quote-with-coupon")
    ApiResponse<MemberCheckoutQuoteView> quoteWithCoupon(@RequestBody MemberInternalCartCouponCheckoutCommand command);
}
