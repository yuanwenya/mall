package com.yuan.malladmin.service;

import com.yuan.malladmin.cache.ProductDetailCache;
import com.yuan.malladmin.cache.ProductRebuildLock;
import com.yuan.malladmin.dto.ProductDetail;
import com.yuan.malladmin.exception.ProductReadBusyException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Component
public class ProductRebuildCoordinator {
    private static final Logger log = LoggerFactory.getLogger(ProductRebuildCoordinator.class);
    private final ProductRebuildLock locks;
    private final ProductDetailCache cache;
    private final boolean enabled;
    private final long waitTimeoutMs;
    private final long pollIntervalMs;

    public ProductRebuildCoordinator(ProductRebuildLock locks, ProductDetailCache cache,
            @Value("${mall.cache.rebuild-lock.enabled:false}") boolean enabled,
            @Value("${mall.cache.rebuild-lock.wait-timeout-ms:1000}") long waitTimeoutMs,
            @Value("${mall.cache.rebuild-lock.poll-interval-ms:50}") long pollIntervalMs) {
        if (waitTimeoutMs < 1 || waitTimeoutMs > 10000 || pollIntervalMs < 1 || pollIntervalMs > 1000) {
            throw new IllegalArgumentException("共享重建等待须为1至10000毫秒，检查间隔1至1000毫秒");
        }
        this.locks = locks;
        this.cache = cache;
        this.enabled = enabled;
        this.waitTimeoutMs = waitTimeoutMs;
        this.pollIntervalMs = pollIntervalMs;
    }

    public ProductDetail load(Long productId, ProductDetailCache.Lookup initial,
            Function<ProductDetailCache.Lookup, ProductDetail> loader) {
        if (productId == null || productId <= 0) throw new IllegalArgumentException("商品id必须大于0");
        Objects.requireNonNull(loader, "商品读取函数不能为空");
        // 开关关闭、缓存已不可用或已有命中结果时，保留原来的读取路径。
        if (!enabled || initial == null || initial.status() != ProductDetailCache.Status.MISS) {
            return loader.apply(initial);
        }

        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitTimeoutMs);
        boolean firstAttempt = true;
        while (true) {
            if (Thread.currentThread().isInterrupted()) throw new ProductReadBusyException();
            if (!firstAttempt && deadline - System.nanoTime() <= 0) throw new ProductReadBusyException();
            firstAttempt = false;
            ProductRebuildLock.Lease lease;
            try {
                lease = locks.tryAcquire(productId);
            } catch (DataAccessException ex) {
                logFailure("获取锁", productId, ex);
                // null快照要求Service受限查库，但本次不写缓存。
                return loader.apply(null);
            }
            if (lease != null) return loadOwned(productId, lease, loader);

            ProductDetailCache.Lookup latest = lookup(productId);
            if (latest == null || latest.status() != ProductDetailCache.Status.MISS) {
                return loader.apply(latest);
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new ProductReadBusyException();
            LockSupport.parkNanos(Math.min(TimeUnit.MILLISECONDS.toNanos(pollIntervalMs), remaining));
        }
    }

    private ProductDetail loadOwned(Long productId, ProductRebuildLock.Lease lease,
            Function<ProductDetailCache.Lookup, ProductDetail> loader) {
        try {
            // 竞争期间其他实例可能已回填，持锁后再读；其快照才紧接本次查库。
            return loader.apply(lookup(productId));
        } finally {
            try {
                if (!locks.release(lease)) {
                    log.debug("商品重建锁已过期或归属改变，商品id={}", productId);
                }
            } catch (RuntimeException ex) {
                // 清理失败不能覆盖原查询异常，也不丢弃已成功的数据库结果。
                logFailure("释放锁", productId, ex);
            }
        }
    }

    private ProductDetailCache.Lookup lookup(Long productId) {
        try {
            return cache.get(productId);
        } catch (DataAccessException ex) {
            logFailure("重查缓存", productId, ex);
            return null;
        }
    }

    private void logFailure(String action, Long productId, RuntimeException ex) {
        log.warn("商品共享重建{}失败，商品id={}，异常类型={}", action, productId, ex.getClass().getSimpleName());
    }
}
