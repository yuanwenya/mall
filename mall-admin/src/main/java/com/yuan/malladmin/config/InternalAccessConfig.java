package com.yuan.malladmin.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.filter.InternalCredentialFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration(proxyBeanMethods = false)
public class InternalAccessConfig {
    @Bean
    public FilterRegistrationBean<InternalCredentialFilter> internalCredentialFilterRegistration(
            @Value("${mall.internal.credential:}") String credential,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<InternalCredentialFilter> registration =
                new FilterRegistrationBean<>(new InternalCredentialFilter(credential, objectMapper));
        registration.setName("internalCredentialFilter");
        registration.addUrlPatterns("/internal", "/internal/*");
        registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.FORWARD);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        registration.setAsyncSupported(true);
        return registration;
    }
}
