package com.yuan.malladmin.service;

import com.yuan.malladmin.mapper.AdminAccountMapper;
import com.yuan.malladmin.model.AdminAccount;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"local", "bootstrap"})
public class AdminBootstrapService {
    private final AdminAccountMapper accountMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapService(AdminAccountMapper accountMapper, PasswordEncoder passwordEncoder) {
        this.accountMapper = accountMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean initialize(String username, String password) {
        String normalized = username == null ? "" : username.trim();
        if (!normalized.matches("[A-Za-z0-9][A-Za-z0-9_.-]{2,63}")) {
            throw new IllegalStateException("初始化用户名须为3至64位字母、数字、下划线、点或短横线，且首位为字母或数字");
        }
        if (password == null || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("初始化密码至少12个字符，UTF-8编码不得超过72字节");
        }
        if (accountMapper.selectByUsername(normalized) != null) {
            // 重复执行不覆盖密码、不重新启用账号，也不自动补授角色。
            return false;
        }
        AdminAccount account = new AdminAccount();
        account.setUsername(normalized);
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setEnabled(1);
        account.setAuthzVersion(0L);
        if (accountMapper.insert(account) != 1 || account.getId() == null) {
            throw new IllegalStateException("初始化账号插入结果异常");
        }
        if (accountMapper.insertRoleByCode(account.getId(), "PRODUCT_MANAGER") != 1) {
            throw new IllegalStateException("初始化角色不存在或未启用");
        }
        return true;
    }
}
