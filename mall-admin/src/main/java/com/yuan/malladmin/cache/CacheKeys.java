package com.yuan.malladmin.cache;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CacheKeys {
    private final String prefix;

    public CacheKeys(@Value("${mall.cache.key-prefix}") String prefix) {
        if (prefix == null || !prefix.matches("[A-Za-z0-9:_-]{1,64}")) {
            throw new IllegalArgumentException("缓存key前缀须为1至64位字母、数字、冒号、下划线或短横线");
        }
        this.prefix = prefix;
    }

    public String productDetail(Long productId) {
        return productScope(productId) + ":detail";
    }

    public String productFence(Long productId) {
        return productScope(productId) + ":fence";
    }

    public String productRebuildLock(Long productId) {
        return productScope(productId) + ":rebuild-lock";
    }

    private String productScope(Long productId) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("商品id必须大于0");
        }
        // 同一商品的key共用hash tag，供Redis Cluster在同一槽执行脚本。
        return prefix + ":product:v2:{product:" + productId + "}";
    }
}
