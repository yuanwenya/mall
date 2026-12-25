package com.yuan.mallauth.service;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallauth.protection.AccountDependencyFacade;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.AuthUnavailableException;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Qualifier;

@Service
public class AuthSessionService {
    private final AccountDependencyFacade accountDependency;
    private final StpLogic adminStpLogic;

    public AuthSessionService(AccountDependencyFacade accountDependency,
                                @Qualifier("adminStpLogic") StpLogic adminStpLogic) {
        this.accountDependency = accountDependency;
        this.adminStpLogic = adminStpLogic;
    }

    public LoginTokenView login(AdminLoginCommand command) {
        AdminPrincipal principal = accountDependency.verify(command);
        adminStpLogic.login(principal.id());
        // 每个Token保留自己的登录快照，避免同账号的新登录覆盖旧Token版本。
        // 只存跨服务可识别的标量，避免依赖auth私有DTO类型。
        adminStpLogic.getTokenSession().set("username", principal.username())
                .set("authzVersion", principal.authzVersion());
        String token = adminStpLogic.getTokenValue();
        long expiresIn = adminStpLogic.getTokenTimeout();
        if (token == null || token.isBlank() || expiresIn <= 0) {
            throw new AuthUnavailableException();
        }
        String prefix = adminStpLogic.getConfigOrGlobal().getTokenPrefix();
        String tokenHead = prefix == null || prefix.isBlank() ? "" : prefix + " ";
        return new LoginTokenView(adminStpLogic.getTokenName(), tokenHead, token, expiresIn, principal);
    }

    public AdminPrincipal current() {
        adminStpLogic.checkLogin();
        long id = adminStpLogic.getLoginIdAsLong();
        SaSession session = adminStpLogic.getTokenSession(false);
        if (session == null) {
            // 老格式会话不回退到Account-Session，要求重新登录。
            throw NotLoginException.newInstance(adminStpLogic.getLoginType(),
                    NotLoginException.INVALID_TOKEN, "登录状态已失效，请重新登录", null);
        }
        Object username = session.get("username");
        Object version = session.get("authzVersion");
        if (!(username instanceof String name) || name.isBlank() || !(version instanceof Number number)) {
            throw new AuthUnavailableException();
        }
        return new AdminPrincipal(id, name, "admin", number.longValue());
    }

    public void logout() {
        adminStpLogic.checkLogin();
        adminStpLogic.logout();
    }
}
