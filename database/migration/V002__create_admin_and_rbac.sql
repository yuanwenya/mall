CREATE TABLE ums_admin (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt密码哈希',
    enabled TINYINT NOT NULL DEFAULT 1,
    authz_version BIGINT NOT NULL DEFAULT 0 COMMENT '权限变更版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_username (username),
    CONSTRAINT chk_admin_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT chk_admin_authz_version CHECK (authz_version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE ums_role (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (code),
    CONSTRAINT chk_role_enabled CHECK (enabled IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE ums_resource (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(100) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_resource_code (code),
    CONSTRAINT chk_resource_enabled CHECK (enabled IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE ums_admin_role_relation (
    admin_id BIGINT UNSIGNED NOT NULL,
    role_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (admin_id, role_id),
    KEY idx_admin_role_role (role_id),
    CONSTRAINT fk_admin_role_admin FOREIGN KEY (admin_id) REFERENCES ums_admin (id),
    CONSTRAINT fk_admin_role_role FOREIGN KEY (role_id) REFERENCES ums_role (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE ums_role_resource_relation (
    role_id BIGINT UNSIGNED NOT NULL,
    resource_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (role_id, resource_id),
    KEY idx_role_resource_resource (resource_id),
    CONSTRAINT fk_role_resource_role FOREIGN KEY (role_id) REFERENCES ums_role (id),
    CONSTRAINT fk_role_resource_resource FOREIGN KEY (resource_id) REFERENCES ums_resource (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

INSERT INTO ums_role (id, code, name)
VALUES (1, 'PRODUCT_MANAGER', '商品维护者'), (2, 'PRODUCT_READER', '商品查看者');

INSERT INTO ums_resource (id, code, name)
VALUES
    (1, 'product:read', '查询商品'),
    (2, 'product:write', '维护商品'),
    (3, 'order:read', '查询订单'),
    (4, 'role:grant', '分配角色权限'),
    (5, 'export:create', '创建导出任务'),
    (6, 'export:read', '查询导出任务');

INSERT INTO ums_role_resource_relation (role_id, resource_id)
VALUES (1, 1), (1, 2), (2, 1);

-- 账号及其角色关系在后续受控初始化步骤创建，此处不写默认账号或密码。
