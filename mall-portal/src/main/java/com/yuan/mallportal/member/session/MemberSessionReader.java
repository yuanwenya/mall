package com.yuan.mallportal.member.session;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.model.MemberIdentity;

/** Reads the existing member TokenSession; does not issue tokens or trust request identity fields. */
public class MemberSessionReader {
    private final StpLogic memberLogic;

    public MemberSessionReader(StpLogic memberLogic) {
        if (memberLogic == null || !"member".equals(memberLogic.getLoginType())) {
            throw new IllegalArgumentException("会员会话读取器必须使用member登录类型");
        }
        this.memberLogic = memberLogic;
    }

    public MemberIdentity current() {
        try {
            memberLogic.checkLogin();
            long id = memberLogic.getLoginIdAsLong();
            var session = memberLogic.getTokenSession(false);
            if (session == null) {
                throw new MemberAccessRejectedException();
            }
            Object username = session.get("username");
            Object version = session.get("authVersion");
            if (id <= 0 || !(username instanceof String name) || name.isBlank()
                    || !(version instanceof Long || version instanceof Integer)) {
                throw new MemberAccessRejectedException();
            }
            long authVersion = ((Number) version).longValue();
            if (authVersion < 0) {
                throw new MemberAccessRejectedException();
            }
            return new MemberIdentity(id, name, "member", authVersion);
        } catch (NotLoginException ex) {
            throw new MemberAccessRejectedException();
        }
    }
}
