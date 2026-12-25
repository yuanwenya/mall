package com.yuan.malladmin.service;

import com.yuan.malladmin.dto.ProductDetail;
import com.yuan.malladmin.exception.ProductReadBusyException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ProductLoadCoordinator {
    private final ConcurrentHashMap<Long, CompletableFuture<ProductDetail>> inFlight = new ConcurrentHashMap<>();
    private final Semaphore loadPermits;
    private final Semaphore waitPermits;
    private final long waitTimeoutMs;

    public ProductLoadCoordinator(
            @Value("${mall.cache.max-concurrent-loads:8}") int maxConcurrentLoads,
            @Value("${mall.cache.max-concurrent-waiters:64}") int maxConcurrentWaiters,
            @Value("${mall.cache.wait-timeout-ms:1500}") long waitTimeoutMs) {
        if (maxConcurrentLoads < 1 || maxConcurrentLoads > 1024
                || maxConcurrentWaiters < 1 || maxConcurrentWaiters > 4096
                || waitTimeoutMs < 1 || waitTimeoutMs > 10000) {
            throw new IllegalArgumentException("回源数须为1至1024，等待数1至4096，等待超时1至10000毫秒");
        }
        this.loadPermits = new Semaphore(maxConcurrentLoads);
        this.waitPermits = new Semaphore(maxConcurrentWaiters);
        this.waitTimeoutMs = waitTimeoutMs;
    }

    public ProductDetail load(Long productId, Supplier<ProductDetail> loader) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("商品id必须大于0");
        }
        Objects.requireNonNull(loader, "回源函数不能为空");
        CompletableFuture<ProductDetail> existing = inFlight.get(productId);
        if (existing != null) return await(existing);

        // 先限制负责人数量，避免不同商品的进行中记录无界增长。
        if (!loadPermits.tryAcquire()) {
            existing = inFlight.get(productId);
            if (existing != null) return await(existing);
            throw new ProductReadBusyException();
        }
        CompletableFuture<ProductDetail> mine = new CompletableFuture<>();
        existing = inFlight.putIfAbsent(productId, mine);
        if (existing != null) {
            // 同商品的另一个请求先注册成功，本请求转为等待者，归还多拿的回源许可。
            loadPermits.release();
            return await(existing);
        }

        try {
            // 仍由当前请求线程执行；创建Future不会自动启动线程或线程池。
            ProductDetail result = Objects.requireNonNull(loader.get(), "商品回源结果不能为空");
            mine.complete(result);
            return result;
        } catch (RuntimeException | Error ex) {
            mine.completeExceptionally(ex);
            throw ex;
        } finally {
            inFlight.remove(productId, mine);
            loadPermits.release();
        }
    }

    private ProductDetail await(CompletableFuture<ProductDetail> existing) {
        if (!waitPermits.tryAcquire()) throw new ProductReadBusyException();
        try {
            return existing.get(waitTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ProductReadBusyException();
        } catch (TimeoutException ex) {
            // 只结束本等待请求，不取消负责人，也不清理它仍在执行的记录。
            throw new ProductReadBusyException();
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("商品回源执行失败", cause);
        } finally {
            waitPermits.release();
        }
    }
}
