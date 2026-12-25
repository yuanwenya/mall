package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberLoginRejectedException;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class MemberCredentialService {
    private final MemberAccountMapper mapper;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public MemberCredentialService(MemberAccountMapper mapper,
                                    @Qualifier("memberPasswordEncoder") PasswordEncoder encoder) {
        this.mapper = mapper;
        this.encoder = encoder;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    public MemberIdentity verify(String username, String password) {
        if (username == null || password == null) {
            throw new MemberLoginRejectedException();
        }
        String normalized = username.trim();
        if (normalized.isBlank() || normalized.length() > 64 || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new MemberLoginRejectedException();
        }
        var credentials = mapper.selectCredentialsByUsername(normalized);
        String hash = credentials == null ? dummyHash : credentials.passwordHash();
        if (hash == null || !hash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalStateException("会员密码哈希格式异常");
        }
        boolean matched;
        try {
            matched = encoder.matches(password, hash);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("会员密码哈希无法校验", ex);
        }
        if (credentials == null || !matched || credentials.status() != 1) {
            throw new MemberLoginRejectedException();
        }
        if (credentials.id() <= 0 || credentials.authVersion() < 0) {
            throw new IllegalStateException("会员身份数据无效");
        }
        return new MemberIdentity(credentials.id(), credentials.username(), "member", credentials.authVersion());
    }
}
