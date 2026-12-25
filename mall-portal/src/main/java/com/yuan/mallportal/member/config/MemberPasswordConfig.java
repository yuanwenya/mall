package com.yuan.mallportal.member.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
public class MemberPasswordConfig {
    @Bean
    public PasswordEncoder memberPasswordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
