package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberRegistrationRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Internal account creation only; no public registration endpoint or automatic login. */
@Service
public class MemberRegistrationService {
    private final MemberAccountMapper mapper;
    private final PasswordEncoder encoder;

    public MemberRegistrationService(MemberAccountMapper mapper,
                                      @Qualifier("memberPasswordEncoder") PasswordEncoder encoder) {
        this.mapper = mapper;
        this.encoder = encoder;
    }

    @Transactional
    public MemberIdentity register(String username, String password) {
        if (username == null || username.trim().isBlank() || username.trim().length() > 64
                || password == null || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("会员用户名或密码格式无效");
        }
        String normalized = username.trim();
        String hash = encoder.encode(password);
        int inserted;
        try {
            inserted = mapper.insertAccount(normalized, hash);
        } catch (DuplicateKeyException ex) {
            throw new MemberRegistrationRejectedException(ex);
        }
        if (inserted != 1) {
            throw new IllegalStateException("会员账号创建失败");
        }
        var created = mapper.selectCredentialsByUsername(normalized);
        if (created == null || created.id() <= 0 || created.status() != 1 || created.authVersion() != 0) {
            throw new IllegalStateException("新会员账号读取异常");
        }
        return new MemberIdentity(created.id(), created.username(), "member", created.authVersion());
    }
}
