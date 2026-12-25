package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Internal password change with one atomic write; no account creation or HTTP endpoint. */
@Service
public class MemberPasswordService {
    private final MemberAccountService accounts;
    private final MemberCredentialService credentials;
    private final MemberAccountMapper mapper;
    private final PasswordEncoder encoder;

    public MemberPasswordService(MemberAccountService accounts, MemberCredentialService credentials,
                                   MemberAccountMapper mapper,
                                   @Qualifier("memberPasswordEncoder") PasswordEncoder encoder) {
        this.accounts = accounts;
        this.credentials = credentials;
        this.mapper = mapper;
        this.encoder = encoder;
    }

    public long changePassword(MemberIdentity identity, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.isBlank()
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("新密码不能为空且UTF-8长度不能超过72字节");
        }
        var account = accounts.requireActiveAccount(identity);
        var verified = credentials.verify(account.username(), oldPassword);
        if (verified.id() != identity.id() || verified.authVersion() != identity.authVersion()) {
            throw new MemberAccessRejectedException();
        }
        if (identity.authVersion() == Long.MAX_VALUE) {
            throw new IllegalStateException("会员身份版本达到上限");
        }
        String hash = encoder.encode(newPassword);
        int changed = mapper.changePasswordAndAdvanceVersion(identity.id(), hash, identity.authVersion());
        if (changed != 1) {
            throw new MemberAccessRejectedException();
        }
        return identity.authVersion() + 1;
    }
}
