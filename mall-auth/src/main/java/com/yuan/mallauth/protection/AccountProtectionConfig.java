package com.yuan.mallauth.protection;

import com.yuan.mallauth.exception.LoginRejectedException;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AccountProtectionConfig {
    public static CircuitBreakerConfig circuitConfig() {
        return CircuitBreakerConfig.custom()
                .slidingWindowSize(10).minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .slowCallDurationThreshold(Duration.ofMillis(1500)).slowCallRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(2)
                .ignoreExceptions(LoginRejectedException.class)
                .build();
    }

    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> accountCircuitCustomizer() {
        return factory -> factory.configure(builder -> builder.circuitBreakerConfig(circuitConfig()),
                "adminAccount");
    }

    @Bean
    public Bulkhead accountBulkhead(MeterRegistry meters) {
        // No waiting queue or background executor: retain the calling servlet thread and its MDC.
        Bulkhead bulkhead = Bulkhead.of("adminAccount", BulkheadConfig.custom()
                .maxConcurrentCalls(4).maxWaitDuration(Duration.ZERO).build());
        meters.gauge("mall.auth.account.available", bulkhead,
                value -> value.getMetrics().getAvailableConcurrentCalls());
        return bulkhead;
    }
}
