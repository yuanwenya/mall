package com.yuan.malladmin.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "mall.cache.invalidation.enabled", havingValue = "true")
public class CacheInvalidationSchedulingConfig {
}
