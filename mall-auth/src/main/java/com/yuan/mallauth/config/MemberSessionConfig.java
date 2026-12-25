package com.yuan.mallauth.config;

import cn.dev33.satoken.stp.StpLogic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class MemberSessionConfig {
    @Bean
    public StpLogic memberStpLogic() {
        return new StpLogic("member");
    }
}
