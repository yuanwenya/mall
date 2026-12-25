package com.yuan.mallgateway.protection;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Obtains an identity from auth /me, never from a userId header or unverified token payload. */
public final class VerifiedIdentityKeyResolver implements KeyResolver {
    private final WebClient auth;
    private final String loginType;
    public VerifiedIdentityKeyResolver(WebClient auth, String loginType) {
        if (!"admin".equals(loginType) && !"member".equals(loginType)) throw new IllegalArgumentException();
        this.auth = auth; this.loginType = loginType;
    }
    public Mono<String> resolve(ServerWebExchange exchange) {
        String token = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (token == null || !token.matches("Bearer [A-Za-z0-9_-]{16,256}")) {
            return Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        }
        return auth.get().uri("/auth/" + loginType + "/me")
                .header(HttpHeaders.AUTHORIZATION, token)
                .exchangeToMono(response -> {
                    if (response.statusCode().value() == 401) {
                        return Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
                    }
                    if (!response.statusCode().is2xxSuccessful()) {
                        return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
                    }
                    return response.bodyToMono(JsonNode.class).flatMap(body -> {
                        var principal = body.path("data");
                        if (body.path("code").asInt(-1) != 200
                                || !principal.path("id").isIntegralNumber()
                                || !principal.path("id").canConvertToLong()
                                || principal.path("id").asLong() <= 0
                                || !loginType.equals(principal.path("loginType").asText())) {
                            return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
                        }
                        return Mono.just(loginType + ":" + principal.path("id").asLong());
                    }).switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)));
                }).timeout(java.time.Duration.ofMillis(1500))
                .onErrorMap(error -> error instanceof ResponseStatusException ? error
                        : new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
