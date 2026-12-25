package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberPrincipal;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "mall-portal", contextId = "memberAccountStateClient",
        url = "${mall.clients.portal-url:}", configuration = InternalAccountClientConfig.class)
public interface MemberAccountStateClient {
    @PostMapping("/internal/member/accounts/current")
    ApiResponse<MemberPrincipal> current(@RequestBody MemberPrincipal snapshot);
}
