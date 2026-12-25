package com.yuan.malladmin.controller;

import com.yuan.malladmin.common.ApiResponse;
import com.yuan.malladmin.dto.AdminCredentialCommand;
import com.yuan.malladmin.dto.AdminIdentity;
import com.yuan.malladmin.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/admin/accounts")
public class InternalAccountController {
    private final AccountService accountService;

    public InternalAccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/verify")
    public ApiResponse<AdminIdentity> verify(@Valid @RequestBody AdminCredentialCommand command) {
        return new ApiResponse<>(200, "核验成功", accountService.verifyCredentials(command));
    }
}
