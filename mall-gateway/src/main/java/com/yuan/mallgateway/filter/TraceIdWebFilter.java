package com.yuan.mallgateway.filter;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdWebFilter implements WebFilter {
    public static final String HEADER = "X-Trace-Id";
    private static final Logger log = LoggerFactory.getLogger(TraceIdWebFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        var request = exchange.getRequest().mutate()
                .headers(headers -> headers.set(HEADER, traceId)).build();
        exchange.getResponse().getHeaders().set(HEADER, traceId);
        exchange.getResponse().beforeCommit(() -> {
            exchange.getResponse().getHeaders().set(HEADER, traceId);
            return Mono.empty();
        });
        long started = System.nanoTime();
        return chain.filter(exchange.mutate().request(request).build())
                .doOnSuccess(ignored -> {
                    var status = exchange.getResponse().getStatusCode();
                    log.info("traceId={} HTTP {} {} status={} durationMs={}", traceId,
                            request.getMethod(), request.getPath().value(),
                            status == null ? 200 : status.value(),
                            (System.nanoTime() - started) / 1_000_000);
                })
                .doOnError(error -> log.warn(
                        "traceId={} HTTP {} {} failed type={} durationMs={}", traceId,
                        request.getMethod(), request.getPath().value(),
                        error.getClass().getSimpleName(),
                        (System.nanoTime() - started) / 1_000_000));
    }
}
