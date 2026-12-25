package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberInternalCheckoutCommand;
import com.yuan.mallauth.dto.MemberCheckoutQuoteView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "mall-portal", contextId = "memberCheckoutClient",
        url = "${mall.clients.portal-url:}", configuration = InternalAccountClientConfig.class)
public interface MemberCheckoutClient {
    @PostMapping("/internal/member/checkout/quote-without-coupon")
    ApiResponse<MemberCheckoutQuoteView> quoteWithoutCoupon(@RequestBody MemberInternalCheckoutCommand command);
}
