package com.yuan.mallmemberapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallportal.config.CheckoutPricingConfig;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@ComponentScan("com.yuan.mallportal.member")
@MapperScan({"com.yuan.mallportal.member.mapper", "com.yuan.mallportal.mapper"})
@Import({CheckoutPricingConfig.class, com.yuan.mallportal.deployment.DeploymentMetricsConfiguration.class})
public class MemberApiConfiguration {
    @Bean
    public FilterRegistrationBean<MemberInternalAccessFilter> memberInternalAccessFilter(
            @Value("${mall.internal.credential:}") String credential, ObjectMapper mapper) {
        var registration = new FilterRegistrationBean<>(new MemberInternalAccessFilter(credential, mapper));
        // All member business endpoints are /internal/*; management runs on a separate port.
        registration.addUrlPatterns("/internal/*");
        registration.setOrder(-100);
        return registration;
    }
}
