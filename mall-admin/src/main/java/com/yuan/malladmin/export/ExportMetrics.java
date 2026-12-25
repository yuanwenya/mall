package com.yuan.malladmin.export;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.LongAdder;

public final class ExportMetrics {
    public final LongAdder accepted = new LongAdder(), started = new LongAdder(),
            succeeded = new LongAdder(), failed = new LongAdder(), cancelled = new LongAdder(),
            rejected = new LongAdder(), futureErrors = new LongAdder(), cleanupErrors = new LongAdder();
    public Map<String,Long> snapshot(ThreadPoolExecutor pool) {
        var result = new LinkedHashMap<String,Long>();
        result.put("accepted", accepted.sum()); result.put("started", started.sum());
        result.put("succeeded", succeeded.sum()); result.put("failed", failed.sum());
        result.put("cancelled", cancelled.sum()); result.put("rejected", rejected.sum());
        result.put("futureErrors", futureErrors.sum()); result.put("cleanupErrors", cleanupErrors.sum());
        result.put("poolSize", (long)pool.getPoolSize()); result.put("active", (long)pool.getActiveCount());
        result.put("queueSize", (long)pool.getQueue().size());
        result.put("executorCompleted", pool.getCompletedTaskCount());
        return Map.copyOf(result);
    }
}
