package com.yuan.malladmin.job;

import com.yuan.malladmin.model.CacheInvalidationTask;
import com.yuan.malladmin.service.CacheInvalidationClaimService;
import com.yuan.malladmin.service.CacheInvalidationHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "mall.cache.invalidation.enabled", havingValue = "true")
public class CacheRetryJob {
    private static final Logger log = LoggerFactory.getLogger(CacheRetryJob.class);
    private final CacheInvalidationClaimService claims;
    private final CacheInvalidationHandler handler;
    private final int batchSize;

    public CacheRetryJob(CacheInvalidationClaimService claims, CacheInvalidationHandler handler,
            @Value("${mall.cache.invalidation.batch-size:10}") int batchSize) {
        if (batchSize < 1 || batchSize > 100) throw new IllegalArgumentException("失效任务批量须为1至100");
        this.claims = claims;
        this.handler = handler;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${mall.cache.invalidation.poll-delay-ms:1000}",
            initialDelayString = "${mall.cache.invalidation.initial-delay-ms:10000}")
    public void runBatch() {
        for (int i = 0; i < batchSize; i++) {
            try {
                CacheInvalidationTask task = claims.claimOne();
                if (task == null) return;
                handler.handle(task);
            } catch (RuntimeException ex) {
                // 状态写入失败时不假报成功；保留PROCESSING，租约过期后恢复领取。
                log.error("缓存失效扫描中止，异常类型={}", ex.getClass().getSimpleName());
                return;
            }
        }
    }
}
