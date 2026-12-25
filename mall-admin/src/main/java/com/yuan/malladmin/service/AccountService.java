package com.yuan.malladmin.service;

import com.yuan.malladmin.dto.AdminCredentialCommand;
import com.yuan.malladmin.dto.AdminIdentity;
import com.yuan.malladmin.exception.AuthenticationFailedException;
import com.yuan.malladmin.mapper.AdminAccountMapper;
import com.yuan.malladmin.model.AdminAccount;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final AdminAccountMapper accountMapper;
    private final PasswordEncoder passwordEncoder;
    private final String dummyPasswordHash;

    public AccountService(AdminAccountMapper accountMapper, PasswordEncoder passwordEncoder) {
        this.accountMapper = accountMapper;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public AdminIdentity verifyCredentials(AdminCredentialCommand command) {
        if (command == null || command.getUsername() == null || command.getPassword() == null) {
            throw new AuthenticationFailedException();
        }
        String username = command.getUsername().trim();
        String password = command.getPassword();
        if (username.isBlank() || username.length() > 64 || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AuthenticationFailedException();
        }

        AdminAccount account = accountMapper.selectByUsername(username);
        String hash = account == null ? dummyPasswordHash : account.getPasswordHash();
        if (hash == null || !hash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalStateException("账号密码哈希格式异常");
        }
        // 未找到账号也做一次BCrypt计算，避免完全省略密码核验步骤。
        boolean matched = passwordEncoder.matches(password, hash);
        if (account == null || !matched || !Integer.valueOf(1).equals(account.getEnabled())) {
            throw new AuthenticationFailedException();
        }
        return new AdminIdentity(account.getId(), account.getUsername(), account.getAuthzVersion());
    }
}
