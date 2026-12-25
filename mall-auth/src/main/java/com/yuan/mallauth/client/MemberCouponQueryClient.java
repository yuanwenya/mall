package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberInternalCouponListCommand;
import com.yuan.mallauth.dto.MemberCouponPageView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "mall-portal", contextId = "memberCouponQueryClient",
        url = "${mall.clients.portal-url:}", configuration = InternalAccountClientConfig.class)
public interface MemberCouponQueryClient {
    @PostMapping("/internal/member/coupons/list")
    ApiResponse<MemberCouponPageView> list(@RequestBody MemberInternalCouponListCommand command);
}
