package com.yuan.mallauth.service;

import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.dto.MemberLoginTokenView;
import com.yuan.mallauth.dto.MemberPrincipal;
import com.yuan.mallauth.exception.AuthUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class SaTokenMemberSessionGateway implements MemberSessionGateway {
    private final StpLogic memberStpLogic;

    public SaTokenMemberSessionGateway(@Qualifier("memberStpLogic") StpLogic memberStpLogic) {
        this.memberStpLogic = memberStpLogic;
    }

    @Override
    public MemberLoginTokenView login(MemberPrincipal principal) {
        if (principal == null || principal.id() == null || principal.id() <= 0
                || !"member".equals(principal.loginType()) || principal.username() == null
                || principal.username().isBlank() || principal.authVersion() == null || principal.authVersion() < 0) {
            throw new AuthUnavailableException();
        }
        memberStpLogic.login(principal.id());
        memberStpLogic.getTokenSession().set("username", principal.username())
                .set("authVersion", principal.authVersion());
        String token = memberStpLogic.getTokenValue();
        long expiresIn = memberStpLogic.getTokenTimeout();
        if (token == null || token.isBlank() || expiresIn <= 0) throw new AuthUnavailableException();
        String prefix = memberStpLogic.getConfigOrGlobal().getTokenPrefix();
        return new MemberLoginTokenView(memberStpLogic.getTokenName(),
                prefix == null || prefix.isBlank() ? "" : prefix + " ", token, expiresIn, principal);
    }

    @Override
    public MemberPrincipal currentSnapshot() {
        memberStpLogic.checkLogin();
        long id = memberStpLogic.getLoginIdAsLong();
        var session = memberStpLogic.getTokenSession(false);
        if (session == null) throw invalidSnapshot();
        return readSnapshot(id, session.get("username"), session.get("authVersion"));
    }

    static MemberPrincipal readSnapshot(long id, Object username, Object version) {
        if (id <= 0 || !(username instanceof String name) || name.isBlank()
                || !(version instanceof Long || version instanceof Integer)) {
            throw invalidSnapshot();
        }
        long authVersion = ((Number) version).longValue();
        if (authVersion < 0) throw invalidSnapshot();
        return new MemberPrincipal(id, name, "member", authVersion);
    }

    private static NotLoginException invalidSnapshot() {
        return NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN,
                "会员登录快照无效，请重新登录", null);
    }

    @Override
    public void logout() {
        memberStpLogic.checkLogin();
        memberStpLogic.logout();
    }
}
