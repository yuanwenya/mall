package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberInternalCouponCheckoutCommand;
import com.yuan.mallauth.dto.MemberCheckoutQuoteView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "mall-portal", contextId = "memberCouponCheckoutClient",
        url = "${mall.clients.portal-url:}", configuration = InternalAccountClientConfig.class)
public interface MemberCouponCheckoutClient {
    @PostMapping("/internal/member/checkout/quote-with-coupon")
    ApiResponse<MemberCheckoutQuoteView> quoteWithCoupon(@RequestBody MemberInternalCouponCheckoutCommand command);
}
