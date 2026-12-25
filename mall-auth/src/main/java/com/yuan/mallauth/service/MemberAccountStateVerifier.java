package com.yuan.mallauth.service;

import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.client.MemberAccountStateClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberPrincipal;
import com.yuan.mallauth.exception.AuthUnavailableException;
import feign.FeignException;
import org.springframework.stereotype.Service;

@Service
public class MemberAccountStateVerifier {
    private final MemberAccountStateClient client;
    public MemberAccountStateVerifier(MemberAccountStateClient client) { this.client = client; }

    public MemberPrincipal verify(MemberPrincipal snapshot) {
        if (snapshot == null || snapshot.id() == null || snapshot.id() <= 0
                || !"member".equals(snapshot.loginType())
                || snapshot.authVersion() == null || snapshot.authVersion() < 0) throw expired();
        ApiResponse<MemberPrincipal> result;
        try {
            result = client.current(snapshot);
        } catch (FeignException ex) {
            if (ex.status() == 401) throw expired();
            throw new AuthUnavailableException();
        }
        if (result != null && result.getCode() == 401) throw expired();
        MemberPrincipal current = result == null ? null : result.getData();
        if (result == null || result.getCode() != 200 || current == null
                || !snapshot.id().equals(current.id()) || !snapshot.authVersion().equals(current.authVersion())
                || !"member".equals(current.loginType()) || current.username() == null || current.username().isBlank()) {
            throw new AuthUnavailableException();
        }
        return current;
    }

    private NotLoginException expired() {
        return NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN,
                "会员身份已失效，请重新登录", null);
    }
}
