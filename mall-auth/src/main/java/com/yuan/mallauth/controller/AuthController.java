package com.yuan.mallauth.controller;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.service.AuthSessionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/admin")
public class AuthController {
    private final AuthSessionService sessionService;

    public AuthController(AuthSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginTokenView> login(@Valid @RequestBody AdminLoginCommand command) {
        return new ApiResponse<>(200, "登录成功", sessionService.login(command));
    }

    @GetMapping("/me")
    public ApiResponse<AdminPrincipal> me() {
        return new ApiResponse<>(200, "操作成功", sessionService.current());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        sessionService.logout();
        return new ApiResponse<>(200, "退出成功", null);
    }
}
