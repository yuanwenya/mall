package com.yuan.malladmin.service;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.malladmin.exception.AccessCheckUnavailableException;
import com.yuan.malladmin.exception.AdminSessionInvalidException;
import com.yuan.malladmin.exception.PermissionDeniedException;
import com.yuan.malladmin.mapper.AdminAccountMapper;
import com.yuan.malladmin.model.AdminAccount;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class AdminPermissionService {
    private static final Logger log = LoggerFactory.getLogger(AdminPermissionService.class);
    private final StpLogic adminStpLogic;
    private final AdminAccountMapper accountMapper;

    public AdminPermissionService(StpLogic adminStpLogic, AdminAccountMapper accountMapper) {
        this.adminStpLogic = adminStpLogic;
        this.accountMapper = accountMapper;
    }

    public void require(String permission) {
        requireAndGetId(permission);
    }

    /** Returns only the identity validated together with account and permission state. */
    public long requireAndGetId(String permission) {
        try {
            adminStpLogic.checkLogin();
            long adminId = adminStpLogic.getLoginIdAsLong();
            // ID仅来自已验证会话，不接受客户端传入的adminId。
            AdminAccount account = accountMapper.selectAccessStateById(adminId);
            if (account == null || !Integer.valueOf(1).equals(account.getEnabled())) {
                throw new AdminSessionInvalidException();
            }
            SaSession tokenSession = adminStpLogic.getTokenSession(false);
            if (tokenSession == null) {
                throw new AdminSessionInvalidException();
            }
            Object sessionVersion = tokenSession.get("authzVersion");
            if (!(sessionVersion instanceof Number version)
                    || account.getAuthzVersion() == null
                    || version.longValue() != account.getAuthzVersion().longValue()) {
                throw new AdminSessionInvalidException();
            }
            List<String> permissions = accountMapper.selectPermissionCodesByAdminId(adminId);
            if (permissions == null || !permissions.contains(permission)) {
                throw new PermissionDeniedException();
            }
            return adminId;
        } catch (DataAccessException ex) {
            // 不放行，不打印可能含连接参数的原始异常。
            log.error("身份或权限核验存储访问失败，异常类型={}", ex.getClass().getSimpleName());
            throw new AccessCheckUnavailableException();
        }
    }
}
