package com.yuan.mallauth.client;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.AdminLoginCommand;
import com.yuan.mallauth.dto.AdminPrincipal;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "mall-admin", url = "${mall.clients.admin-url:}", configuration = InternalAccountClientConfig.class)
public interface AdminAccountClient {
    @PostMapping("/internal/admin/accounts/verify")
    ApiResponse<AdminPrincipal> verify(@RequestBody AdminLoginCommand command);
}
