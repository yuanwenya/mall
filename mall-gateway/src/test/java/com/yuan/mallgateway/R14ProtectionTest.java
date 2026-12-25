package com.yuan.mallgateway;

import com.yuan.mallgateway.protection.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR;

class R14ProtectionTest {
    private final String token="Bearer "+"a".repeat(64);
    private MockServerWebExchange exchange(String path) {
        var exchange=MockServerWebExchange.from(MockServerHttpRequest.post(path)
                .remoteAddress(new InetSocketAddress("127.0.0.1",12345))
                .header(HttpHeaders.AUTHORIZATION,token)
                .header("X-User-Id","999").header("X-Forwarded-For","203.0.113.1"));
        exchange.getAttributes().put(GATEWAY_ROUTE_ATTR,Route.async().id("protected")
                .uri("http://unused").predicate(e->true).build());
        return exchange;
    }
    private WebClient auth(int status,String body) {
        return WebClient.builder().exchangeFunction(request->Mono.just(ClientResponse
                .create(HttpStatus.valueOf(status)).header("Content-Type","application/json")
                .body(body).build())).build();
    }
    private R14RateLimitGatewayFilterFactory factory(boolean enabled,WebClient auth,RedisTokenBucket bucket) {
        return new R14RateLimitGatewayFilterFactory(enabled,new ClientSourceKeyResolver(),auth,bucket,new SimpleMeterRegistry());
    }
    private R14RateLimitGatewayFilterFactory.Config config(R14RateLimitGatewayFilterFactory.Mode mode) {
        var c=new R14RateLimitGatewayFilterFactory.Config(); c.setMode(mode); return c;
    }
    @Test void sourceKeyIgnoresForwardedAndUserHeaders() {
        assertEquals("source:127.0.0.1",new ClientSourceKeyResolver().resolve(exchange("/login")).block());
    }
    @Test void protectedKeyComesFromAuthNotClientUserId() {
        var client=auth(200,"{\"code\":200,\"data\":{\"id\":7,\"loginType\":\"admin\"}}");
        assertEquals("admin:7",new VerifiedIdentityKeyResolver(client,"admin")
                .resolve(exchange("/mall-admin/exports/products")).block());
    }
    @Test void forwardsOnlyBearerForIdentityVerification() {
        var seen=new AtomicReference<org.springframework.web.reactive.function.client.ClientRequest>();
        var client=WebClient.builder().exchangeFunction(request->{seen.set(request);return Mono.just(ClientResponse.create(HttpStatus.OK)
                .header("Content-Type","application/json").body("{\"code\":200,\"data\":{\"id\":7,\"loginType\":\"admin\"}}").build());}).build();
        new VerifiedIdentityKeyResolver(client,"admin").resolve(exchange("/anything")).block();
        assertEquals("/auth/admin/me",seen.get().url().getPath());
        assertEquals(token,seen.get().headers().getFirst(HttpHeaders.AUTHORIZATION));
        assertNull(seen.get().headers().getFirst("X-User-Id"));
        assertNull(seen.get().headers().getFirst("X-Internal-Credential"));
    }
    @Test void invalidSessionIs401AndDoesNotBecomeAKey() {
        var error=assertThrows(ResponseStatusException.class,()->new VerifiedIdentityKeyResolver(auth(401,"{}"),"admin").resolve(exchange("/x")).block());
        assertEquals(401,error.getStatusCode().value());
    }
    @Test void wrongLoginTypeFailsClosed() {
        var error=assertThrows(ResponseStatusException.class,()->new VerifiedIdentityKeyResolver(auth(200,"{\"code\":200,\"data\":{\"id\":7,\"loginType\":\"member\"}}"),"admin").resolve(exchange("/x")).block());
        assertEquals(503,error.getStatusCode().value());
    }
    @Test void emptyIdentityBodyFailsClosed() {
        assertThrows(ResponseStatusException.class,()->new VerifiedIdentityKeyResolver(auth(200,""),"member").resolve(exchange("/x")).block());
    }
    @Test void authTransportFailureIs503() {
        var client=WebClient.builder().exchangeFunction(request->Mono.error(new java.net.ConnectException())).build();
        var error=assertThrows(ResponseStatusException.class,()->new VerifiedIdentityKeyResolver(client,"member").resolve(exchange("/x")).block());
        assertEquals(503,error.getStatusCode().value());
    }
    @Test void deniedBucketReturns429WithoutForwarding() {
        var bucket=mock(RedisTokenBucket.class);when(bucket.allow(anyString(),anyString())).thenReturn(Mono.just(false));
        var forwards=new AtomicInteger();
        var error=assertThrows(ResponseStatusException.class,()->factory(true,auth(200,"{}"),bucket)
                .apply(config(R14RateLimitGatewayFilterFactory.Mode.LOGIN))
                .filter(exchange("/mall-auth/auth/admin/login"),e->{forwards.incrementAndGet();return Mono.empty();}).block());
        assertEquals(429,error.getStatusCode().value());assertEquals(0,forwards.get());
    }
    @Test void redisFailureReturns503WithoutForwarding() {
        var bucket=mock(RedisTokenBucket.class);when(bucket.allow(anyString(),anyString())).thenReturn(Mono.error(new IllegalStateException("redis down")));
        var error=assertThrows(ResponseStatusException.class,()->factory(true,auth(200,"{}"),bucket)
                .apply(config(R14RateLimitGatewayFilterFactory.Mode.LOGIN))
                .filter(exchange("/mall-auth/auth/admin/login"),e->{fail("must not forward");return Mono.empty();}).block());
        assertEquals(503,error.getStatusCode().value());
    }
    @Test void allowedRequestReachesDownstreamWithVerifiedKey() {
        var bucket=mock(RedisTokenBucket.class);when(bucket.allow("protected","admin:7")).thenReturn(Mono.just(true));
        var forwarded=new AtomicInteger();
        factory(true,auth(200,"{\"code\":200,\"data\":{\"id\":7,\"loginType\":\"admin\"}}"),bucket)
                .apply(config(R14RateLimitGatewayFilterFactory.Mode.ADMIN))
                .filter(exchange("/mall-admin/exports/products"),e->{forwarded.incrementAndGet();return Mono.empty();}).block();
        assertEquals(1,forwarded.get());verify(bucket).allow("protected","admin:7");
    }
    @Test void disabledProtectionDoesNotContactAuthOrRedis() {
        var bucket=mock(RedisTokenBucket.class);
        factory(false,auth(500,"{}"),bucket).apply(config(R14RateLimitGatewayFilterFactory.Mode.ADMIN))
                .filter(exchange("/x"),e->Mono.empty()).block();
        verifyNoInteractions(bucket);
    }
    @Test void loginModeDoesNotRateLimitMeOrLogout() {
        var bucket=mock(RedisTokenBucket.class);
        factory(true,auth(500,"{}"),bucket).apply(config(R14RateLimitGatewayFilterFactory.Mode.LOGIN))
                .filter(exchange("/mall-auth/auth/admin/me"),e->Mono.empty()).block();
        verifyNoInteractions(bucket);
    }
    @Test void downstreamFailureIsNotReclassifiedAsRedisFailure() {
        var bucket=mock(RedisTokenBucket.class);when(bucket.allow(anyString(),anyString())).thenReturn(Mono.just(true));
        assertThrows(IllegalArgumentException.class,()->factory(true,auth(200,"{}"),bucket)
                .apply(config(R14RateLimitGatewayFilterFactory.Mode.LOGIN))
                .filter(exchange("/mall-auth/auth/admin/login"),e->Mono.error(new IllegalArgumentException("downstream"))).block());
    }
    @Test void redisKeyIsBoundedAndHasNoTokenOrRawUserId() {
        String key=RedisTokenBucket.key("protected","admin:7");
        assertEquals("mall:rebuild:r14:rate:".length()+64,key.length());
        assertNotEquals(key,RedisTokenBucket.key("other","admin:7"));
        assertNotEquals(key,RedisTokenBucket.key("protected","member:7"));
        assertFalse(key.contains("admin:7"));
    }
    @Test void routeAttachmentsAndProfileSwitchAreExplicit() throws Exception {
        var base=new java.util.Properties();var profile=new java.util.Properties();
        try(var in=getClass().getClassLoader().getResourceAsStream("application.properties")){base.load(in);}
        try(var in=getClass().getClassLoader().getResourceAsStream("application-r14.properties")){profile.load(in);}
        for(int i:new int[]{1,2,16,21,22}) assertEquals("R14RateLimit",base.getProperty("spring.cloud.gateway.server.webflux.routes["+i+"].filters[1].name"));
        assertEquals("false",base.getProperty("mall.protection.enabled"));
        assertEquals("true",profile.getProperty("mall.protection.enabled"));
        assertTrue(profile.stringPropertyNames().stream().noneMatch(k->k.startsWith("spring.cloud.gateway.server.webflux.routes")),"profile must not partially replace route list");
    }
}
