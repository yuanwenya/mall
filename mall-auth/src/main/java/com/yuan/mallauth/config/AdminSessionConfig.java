package com.yuan.mallauth.config;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoForRedisTemplate;
import cn.dev33.satoken.stp.StpLogic;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration(proxyBeanMethods = false)
public class AdminSessionConfig {
    @Bean
    @Primary
    public StpLogic adminStpLogic() {
        return new StpLogic("admin");
    }

    @Bean
    public ApplicationRunner verifyRedisSessionStore(SaTokenDao dao) {
        return args -> {
            if (!(dao instanceof SaTokenDaoForRedisTemplate)) {
                throw new IllegalStateException("登录会话必须使用Redis存储，请检查Sa-Token Redis插件");
            }
        };
    }
}
