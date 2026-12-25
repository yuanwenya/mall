package com.yuan.malladmin.service;

import com.yuan.malladmin.mapper.CacheInvalidationMapper;
import com.yuan.malladmin.model.CacheInvalidationTask;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CacheInvalidationClaimService {
    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationClaimService.class);
    private final CacheInvalidationMapper mapper;
    private final int maxAttempts;
    private final int leaseSeconds;

    public CacheInvalidationClaimService(CacheInvalidationMapper mapper,
            @Value("${mall.cache.invalidation.max-attempts:5}") int maxAttempts,
            @Value("${mall.cache.invalidation.lease-seconds:30}") int leaseSeconds) {
        if (maxAttempts < 1 || maxAttempts > 100 || leaseSeconds < 5 || leaseSeconds > 3600) {
            throw new IllegalArgumentException("失效任务尝试次数须为1至100，租约须为5至3600秒");
        }
        this.mapper = mapper;
        this.maxAttempts = maxAttempts;
        this.leaseSeconds = leaseSeconds;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public CacheInvalidationTask claimOne() {
        CacheInvalidationTask task = mapper.selectDueForUpdate();
        if (task == null) return null;
        if (task.attempts() >= maxAttempts) {
            if (mapper.markExhausted(task.id()) != 1) {
                throw new IllegalStateException("失效任务终止状态更新失败");
            }
            log.error("缓存失效任务耗尽尝试次数，eventId={}", task.eventId());
            return null;
        }
        String owner = UUID.randomUUID().toString().replace("-", "");
        if (mapper.claim(task.id(), owner, leaseSeconds) != 1) {
            throw new IllegalStateException("缓存失效任务领取失败");
        }
        return new CacheInvalidationTask(task.id(), task.eventId(), task.aggregateId(),
                task.aggregateVersion(), task.attempts() + 1, owner);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean markDone(CacheInvalidationTask task) {
        return mapper.markDone(task.id(), task.leaseOwner()) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean markFailed(CacheInvalidationTask task, String errorType) {
        boolean exhausted = task.attempts() >= maxAttempts;
        long delay = Math.min(300, 1L << Math.min(task.attempts(), 8))
                + ThreadLocalRandom.current().nextInt(3);
        boolean updated = mapper.markFailed(task.id(), task.leaseOwner(), exhausted ? "DEAD" : "RETRY",
                delay, errorType) == 1;
        if (updated && exhausted) {
            log.error("缓存失效任务失败进入DEAD，eventId={}", task.eventId());
        }
        return updated;
    }
}
