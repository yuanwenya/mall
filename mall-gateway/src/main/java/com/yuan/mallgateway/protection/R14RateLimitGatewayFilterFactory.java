package com.yuan.mallgateway.protection;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.OrderedGatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR;

@Component
public class R14RateLimitGatewayFilterFactory extends AbstractGatewayFilterFactory<R14RateLimitGatewayFilterFactory.Config> {
    public enum Mode { LOGIN, ADMIN, MEMBER }
    public static class Config {
        private Mode mode;
        public Mode getMode() { return mode; }
        public void setMode(Mode mode) { this.mode = mode; }
    }
    private final boolean enabled;
    private final KeyResolver source, admin, member;
    private final RedisTokenBucket bucket;
    private final MeterRegistry meters;
    public R14RateLimitGatewayFilterFactory(@Value("${mall.protection.enabled:false}") boolean enabled,
            ClientSourceKeyResolver source, @Qualifier("rateIdentityClient") WebClient auth,
            RedisTokenBucket bucket, MeterRegistry meters) {
        super(Config.class);
        this.enabled = enabled; this.source = source; this.bucket = bucket; this.meters = meters;
        this.admin = new VerifiedIdentityKeyResolver(auth, "admin");
        this.member = new VerifiedIdentityKeyResolver(auth, "member");
    }
    public GatewayFilter apply(Config config) {
        if (config.mode == null) throw new IllegalArgumentException("Rate limit mode is required");
        return new OrderedGatewayFilter((exchange, chain) -> {
            if (!enabled || (config.mode == Mode.LOGIN
                    && !exchange.getRequest().getPath().value().endsWith("/login"))) return chain.filter(exchange);
            KeyResolver resolver = switch (config.mode) { case LOGIN -> source; case ADMIN -> admin; case MEMBER -> member; };
            Route route = exchange.getAttribute(GATEWAY_ROUTE_ATTR);
            if (route == null) return reactor.core.publisher.Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
            return resolver.resolve(exchange).flatMap(key -> bucket.allow(route.getId(), key))
                    .switchIfEmpty(reactor.core.publisher.Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)))
                    .onErrorMap(error -> {
                        meters.counter("mall.gateway.rate", "mode", config.mode.name(), "outcome", "unavailable").increment();
                        return error instanceof ResponseStatusException ? error
                                : new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
                    }).flatMap(allowed -> {
                        meters.counter("mall.gateway.rate", "mode", config.mode.name(), "outcome", allowed ? "allowed" : "denied").increment();
                        if (!allowed) return reactor.core.publisher.Mono.error(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS));
                        return chain.filter(exchange);
                    });
        }, -20);
    }
}
