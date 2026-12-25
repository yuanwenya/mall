package com.yuan.mallportal.pricing;

import java.util.Set;

/** Internal server-side scope; an empty SKU list must never mean all products. */
public record CouponScope(Type type, Set<Long> skuIds) {
    public enum Type { ALL, SKU }

    public CouponScope {
        if (type == null || skuIds == null
                || skuIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("券适用范围无效");
        }
        skuIds = Set.copyOf(skuIds);
        if ((type == Type.ALL && !skuIds.isEmpty())
                || (type == Type.SKU && skuIds.isEmpty())) {
            throw new IllegalArgumentException("券范围类型与SKU集合不匹配");
        }
    }
}
