package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberAccount;
import com.yuan.mallportal.member.model.MemberIdentity;
import org.springframework.stereotype.Service;

/** Revalidates a trusted internal identity; does not authenticate a client-supplied identity. */
@Service
public class MemberAccountService {
    private final MemberAccountMapper mapper;

    public MemberAccountService(MemberAccountMapper mapper) {
        this.mapper = mapper;
    }

    public MemberAccount requireActiveAccount(MemberIdentity identity) {
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0
                || !"member".equals(identity.loginType())) {
            throw new MemberAccessRejectedException();
        }
        MemberAccount account = mapper.selectAccountById(identity.id());
        if (account == null) {
            throw new MemberAccessRejectedException();
        }
        if (account.id() != identity.id() || account.integrationPoints() < 0 || account.authVersion() < 0) {
            throw new IllegalStateException("会员账号数据异常");
        }
        if (account.status() != 1 || account.authVersion() != identity.authVersion()) {
            throw new MemberAccessRejectedException();
        }
        return account;
    }
}
