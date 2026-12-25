package com.yuan.mallauth.client;

import feign.RequestInterceptor;
import feign.Retryer;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

public class InternalAccountClientConfig {
    @Bean
    public RequestInterceptor internalCredentialInterceptor(
            @Value("${mall.internal.credential}") String credential) {
        if (!credential.matches("[A-Za-z0-9_-]{32,256}")) {
            throw new IllegalStateException("请为mall-auth配置有效的MALL_INTERNAL_CREDENTIAL");
        }
        return template -> template.header("X-Internal-Credential", credential);
    }

    @Bean
    public RequestInterceptor traceIdInterceptor() {
        return template -> {
            String traceId = MDC.get("traceId");
            template.removeHeader("X-Trace-Id");
            if (traceId != null && traceId.matches("[0-9a-fA-F]{32}")) {
                template.header("X-Trace-Id", traceId);
            }
        };
    }

    @Bean
    public Retryer accountClientRetryer() {
        return Retryer.NEVER_RETRY;
    }
}
