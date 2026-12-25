package com.yuan.mallauth.service;

import com.yuan.mallauth.client.MemberAccountClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberLoginCommand;
import com.yuan.mallauth.dto.MemberPrincipal;
import com.yuan.mallauth.exception.AuthUnavailableException;
import com.yuan.mallauth.exception.LoginRejectedException;
import feign.FeignException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MemberAccountVerifier {
    private static final Logger log = LoggerFactory.getLogger(MemberAccountVerifier.class);
    private final MemberAccountClient client;

    public MemberAccountVerifier(MemberAccountClient client) { this.client = client; }

    public MemberPrincipal verify(MemberLoginCommand command) {
        if (command == null || command.getUsername() == null || command.getPassword() == null) {
            throw new LoginRejectedException();
        }
        String username = command.getUsername().trim();
        String password = command.getPassword();
        if (username.isBlank() || username.length() > 64 || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new LoginRejectedException();
        }
        var normalized = new MemberLoginCommand();
        normalized.setUsername(username);
        normalized.setPassword(password);
        ApiResponse<MemberPrincipal> result;
        try {
            result = client.verify(normalized);
        } catch (FeignException ex) {
            if (ex.status() == 401) throw new LoginRejectedException();
            log.warn("会员账号核验调用失败，HTTP状态={}", ex.status());
            throw new AuthUnavailableException();
        }
        if (result != null && result.getCode() == 401) throw new LoginRejectedException();
        MemberPrincipal principal = result == null ? null : result.getData();
        if (result == null || result.getCode() != 200 || principal == null
                || principal.id() == null || principal.id() <= 0
                || principal.username() == null || principal.username().isBlank()
                || !"member".equals(principal.loginType())
                || principal.authVersion() == null || principal.authVersion() < 0) {
            throw new AuthUnavailableException();
        }
        return principal;
    }
}
