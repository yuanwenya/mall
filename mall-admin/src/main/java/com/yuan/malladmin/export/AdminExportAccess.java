package com.yuan.malladmin.export;

import com.yuan.malladmin.mapper.AdminAccountMapper;
import com.yuan.malladmin.service.AdminPermissionService;

/** Never reads user-supplied owner IDs or request ThreadLocals on a worker. */
public class AdminExportAccess implements ExportAccess {
    private final AdminPermissionService permissions;
    private final AdminAccountMapper accounts;
    public AdminExportAccess(AdminPermissionService permissions, AdminAccountMapper accounts) {
        this.permissions = permissions; this.accounts = accounts;
    }
    public long currentOwner() { return permissions.requireAndGetId("product:read"); }
    public boolean mayRun(long ownerId) {
        var account = accounts.selectAccessStateById(ownerId);
        var codes = accounts.selectPermissionCodesByAdminId(ownerId);
        return account != null && Integer.valueOf(1).equals(account.getEnabled())
                && codes != null && codes.contains("product:read");
    }
}
