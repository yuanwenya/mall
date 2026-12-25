package com.yuan.mallauth.controller;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberLoginCommand;
import com.yuan.mallauth.dto.MemberLoginTokenView;
import com.yuan.mallauth.dto.MemberPrincipal;
import com.yuan.mallauth.service.MemberSessionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/member")
public class MemberAuthController {
    private final MemberSessionService sessions;
    public MemberAuthController(MemberSessionService sessions) { this.sessions = sessions; }

    @PostMapping("/login")
    public ApiResponse<MemberLoginTokenView> login(@RequestBody MemberLoginCommand command) {
        return new ApiResponse<>(200, "登录成功", sessions.login(command));
    }

    @GetMapping("/me")
    public ApiResponse<MemberPrincipal> me() {
        return new ApiResponse<>(200, "操作成功", sessions.current());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        sessions.logout();
        return new ApiResponse<>(200, "退出成功", null);
    }
}
