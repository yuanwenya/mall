package com.yuan.malladmin.service;

import com.yuan.malladmin.cache.ProductDetailCache;
import com.yuan.malladmin.model.CacheInvalidationTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CacheInvalidationHandler {
    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationHandler.class);
    private final ProductDetailCache cache;
    private final CacheInvalidationClaimService claims;

    public CacheInvalidationHandler(ProductDetailCache cache, CacheInvalidationClaimService claims) {
        this.cache = cache;
        this.claims = claims;
    }

    // Redis不放进领取/状态更新的数据库事务，也不允许调用方带事务进入。
    @Transactional(propagation = Propagation.NEVER)
    public void handle(CacheInvalidationTask task) {
        try {
            cache.invalidate(task.aggregateId(), task.aggregateVersion());
        } catch (DataAccessException ex) {
            boolean updated = claims.markFailed(task, ex.getClass().getSimpleName());
            log.warn("缓存版本推进/失效失败，eventId={}，状态已更新={}", task.eventId(), updated);
            return;
        }
        // key本就不存在也必须先推进版本栅栏；Redis脚本成功后才标DONE。
        if (!claims.markDone(task)) {
            log.warn("缓存已失效但任务租约失效，忽略旧执行结果，eventId={}", task.eventId());
        }
    }
}
