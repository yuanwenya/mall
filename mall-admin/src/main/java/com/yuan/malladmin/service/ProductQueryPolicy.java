package com.yuan.malladmin.service;

import com.yuan.malladmin.exception.InvalidRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class ProductQueryPolicy {
    private static final Logger log = LoggerFactory.getLogger(ProductQueryPolicy.class);
    private static final String KEY = "mall.product.query.max-page-size";
    private final Environment environment;
    private volatile Snapshot current;

    public ProductQueryPolicy(Environment environment) {
        this.environment = environment;
        this.current = parse(environment.getProperty(KEY, "100"));
    }

    @EventListener
    public synchronized void onEnvironmentChange(EnvironmentChangeEvent event) {
        if (!event.getKeys().contains(KEY)) {
            return;
        }
        Snapshot candidate;
        try {
            candidate = parse(environment.getProperty(KEY));
        } catch (IllegalArgumentException ex) {
            log.warn("拒绝商品分页配置更新，属性={}，原因={}，保留上限={}",
                    KEY, ex.getMessage(), current.maxPageSize());
            return;
        }
        Snapshot previous = current;
        current = candidate;
        log.info("商品分页配置已应用，原上限={}，新上限={}",
                previous.maxPageSize(), candidate.maxPageSize());
    }

    public void validatePageSize(int pageSize) {
        Snapshot snapshot = current;
        if (pageSize > snapshot.maxPageSize()) {
            throw new InvalidRequestException("商品查询每页条数不能超过" + snapshot.maxPageSize());
        }
    }

    private static Snapshot parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("配置值缺失或为空");
        }
        final int value;
        try {
            value = Integer.parseInt(text.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("配置值必须是整数");
        }
        if (value < 1 || value > 100) {
            throw new IllegalArgumentException("配置值必须在1到100之间");
        }
        return new Snapshot(value);
    }

    private record Snapshot(int maxPageSize) { }
}
