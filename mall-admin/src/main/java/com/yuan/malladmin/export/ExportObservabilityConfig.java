package com.yuan.malladmin.export;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "mall.export.enabled", havingValue = "true")
public class ExportObservabilityConfig {
    @Bean
    public MeterBinder exportMeters(ExportMetrics metrics,
            @Qualifier("statisticsExecutor") ThreadPoolExecutor pool) {
        return registry -> metrics.snapshot(pool).keySet().forEach(name ->
                Gauge.builder("mall.export." + name, () -> metrics.snapshot(pool).get(name))
                        .description("Per JVM export metric; executor completion is not business success")
                        .register(registry));
    }
}
