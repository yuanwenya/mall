package com.yuan.malladmin.cache;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class ProductRebuildLock {
    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>();
    static {
        UNLOCK.setLocation(new ClassPathResource("redis/product-rebuild-unlock.lua"));
        UNLOCK.setResultType(Long.class);
    }
    private final StringRedisTemplate redis;
    private final CacheKeys keys;
    private final Duration leaseTtl;

    public record Lease(Long productId, String token) {
        public Lease {
            if (productId == null || productId <= 0 || token == null || !token.matches("[0-9a-f]{32}")) {
                throw new IllegalArgumentException("重建锁商品id或领取令牌无效");
            }
        }
    }

    public ProductRebuildLock(StringRedisTemplate redis, CacheKeys keys,
            @Value("${mall.cache.rebuild-lock.lease-ms:5000}") long leaseMs) {
        if (leaseMs < 100 || leaseMs > 60000) {
            throw new IllegalArgumentException("重建锁有效期须为100至60000毫秒");
        }
        this.redis = redis;
        this.keys = keys;
        this.leaseTtl = Duration.ofMillis(leaseMs);
    }

    public Lease tryAcquire(Long productId) {
        String key = keys.productRebuildLock(productId);
        String token = UUID.randomUUID().toString().replace("-", "");
        Boolean acquired = redis.opsForValue().setIfAbsent(key, token, leaseTtl);
        if (acquired == null) throw new DataAccessResourceFailureException("重建锁获取结果无效");
        return acquired ? new Lease(productId, token) : null;
    }

    public boolean release(Lease lease) {
        Objects.requireNonNull(lease, "重建锁领取信息不能为空");
        Long removed = redis.execute(UNLOCK, List.of(keys.productRebuildLock(lease.productId())), lease.token());
        if (removed == null || (removed != 0 && removed != 1)) {
            throw new DataAccessResourceFailureException("重建锁释放结果无效");
        }
        return removed == 1;
    }
}
