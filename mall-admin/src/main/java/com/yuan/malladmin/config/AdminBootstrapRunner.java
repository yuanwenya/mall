package com.yuan.malladmin.config;

import com.yuan.malladmin.service.AdminBootstrapService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"local", "bootstrap"})
@ConditionalOnProperty(prefix = "mall.bootstrap", name = "enabled", havingValue = "true")
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private final AdminBootstrapService bootstrapService;
    private final String username;
    private final String password;

    public AdminBootstrapRunner(AdminBootstrapService bootstrapService,
            @Value("${mall.bootstrap.username:}") String username,
            @Value("${mall.bootstrap.password:}") String password) {
        this.bootstrapService = bootstrapService;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (bootstrapService.initialize(username, password)) {
            log.info("本地初始化已创建商品维护账号，请关闭MALL_BOOTSTRAP_ENABLED并移除初始化密码配置");
        } else {
            log.info("本地初始化账号已存在，未修改账号或角色，请关闭MALL_BOOTSTRAP_ENABLED");
        }
    }
}
