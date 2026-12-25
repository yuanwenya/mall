package com.yuan.malladmin.export;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExportObservabilityTest {
    @Test void exportsActualQueueAndBusinessMetricsWithoutExternalServices() {
        var pool=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,new ArrayBlockingQueue<>(2));
        try {
            var metrics=new ExportMetrics();
            var registry=new SimpleMeterRegistry();
            new ExportObservabilityConfig().exportMeters(metrics,pool).bindTo(registry);
            metrics.succeeded.increment();metrics.rejected.increment();
            assertEquals(1,registry.get("mall.export.succeeded").gauge().value());
            assertEquals(1,registry.get("mall.export.rejected").gauge().value());
            assertEquals(0,registry.get("mall.export.queueSize").gauge().value());
        } finally {pool.shutdownNow();}
    }
}
