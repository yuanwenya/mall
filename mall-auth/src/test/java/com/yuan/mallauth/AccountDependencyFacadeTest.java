package com.yuan.mallauth;

import com.yuan.mallauth.client.AdminAccountClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.*;
import com.yuan.mallauth.protection.*;
import com.yuan.mallauth.service.AuthSessionService;
import cn.dev33.satoken.stp.StpLogic;
import feign.FeignException;
import feign.Request;
import feign.Response;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.circuitbreaker.resilience4j.*;
import static org.junit.jupiter.api.Assertions.*;

class AccountDependencyFacadeTest {
    static Resilience4JCircuitBreakerFactory factory(CircuitBreakerRegistry registry) {
        var properties = new Resilience4JConfigurationProperties();
        properties.setDisableTimeLimiter(true);
        properties.setDisableThreadPool(true);
        var factory = new Resilience4JCircuitBreakerFactory(registry,
                TimeLimiterRegistry.ofDefaults(), null, properties);
        new AccountProtectionConfig().accountCircuitCustomizer().customize(factory);
        return factory;
    }
    private record Fixture(AccountDependencyFacade facade, CircuitBreakerRegistry circuits, Bulkhead bulkhead) {}
    private Fixture fixture(AdminAccountClient client) {
        var meters = new SimpleMeterRegistry();
        var circuits = CircuitBreakerRegistry.ofDefaults();
        var bulkhead = new AccountProtectionConfig().accountBulkhead(meters);
        return new Fixture(new AccountDependencyFacade(client, factory(circuits), bulkhead, meters), circuits, bulkhead);
    }
    private AdminPrincipal principal() { return new AdminPrincipal(7L, "learner", "admin", 1L); }
    private AdminLoginCommand command() { return new AdminLoginCommand(); }
    @Test void successReturnsValidatedPrincipalAndReleasesPermit() {
        var f = fixture(c -> new ApiResponse<>(200,"ok",principal()));
        assertEquals(7L, f.facade.verify(command()).id());
        assertEquals(4, f.bulkhead.getMetrics().getAvailableConcurrentCalls());
    }
    @Test void protectedClientExecutesOnCallerThreadAndPreservesMdc() {
        var caller=Thread.currentThread();
        org.slf4j.MDC.put("traceId","r14-test");
        try {
            var f=fixture(c->{assertSame(caller,Thread.currentThread());assertEquals("r14-test",org.slf4j.MDC.get("traceId"));return new ApiResponse<>(200,"ok",principal());});
            f.facade.verify(command());
        } finally {org.slf4j.MDC.clear();}
    }
    @Test void business401DoesNotOpenCircuitEvenAfterManyRequests() {
        var f = fixture(c -> new ApiResponse<>(401,"bad password",null));
        for (int i=0;i<20;i++) assertThrows(LoginRejectedException.class, () -> f.facade.verify(command()));
        var cb=f.circuits.circuitBreaker("adminAccount");
        assertEquals(io.github.resilience4j.circuitbreaker.CircuitBreaker.State.CLOSED,cb.getState());
        assertEquals(0,cb.getMetrics().getNumberOfFailedCalls());
        assertEquals(0,cb.getMetrics().getNumberOfBufferedCalls());
    }
    @Test void http401AlsoRemainsBusinessRejection() {
        var request=Request.create(Request.HttpMethod.POST,"http://unused/verify",Map.of(),null,java.nio.charset.StandardCharsets.UTF_8,null);
        var rejected=FeignException.errorStatus("verify",Response.builder().request(request).status(401).reason("Unauthorized").build());
        var f=fixture(c->{throw rejected;});
        assertThrows(LoginRejectedException.class,()->f.facade.verify(command()));
        assertEquals(0,f.circuits.circuitBreaker("adminAccount").getMetrics().getNumberOfFailedCalls());
    }
    @Test void outagesOpenCircuitAndSixthRequestDoesNotReachClient() {
        var calls=new AtomicInteger();
        var f=fixture(c->{calls.incrementAndGet();throw new AuthUnavailableException();});
        for(int i=0;i<6;i++) assertThrows(AuthUnavailableException.class,()->f.facade.verify(command()));
        assertEquals(5,calls.get());
        assertEquals(io.github.resilience4j.circuitbreaker.CircuitBreaker.State.OPEN,f.circuits.circuitBreaker("adminAccount").getState());
    }
    @Test void halfOpenSuccessfulProbesCloseCircuit() {
        var f=fixture(c->new ApiResponse<>(200,"ok",principal()));
        f.facade.verify(command());
        var cb=f.circuits.circuitBreaker("adminAccount");
        cb.transitionToOpenState(); cb.transitionToHalfOpenState();
        f.facade.verify(command()); f.facade.verify(command());
        assertEquals(io.github.resilience4j.circuitbreaker.CircuitBreaker.State.CLOSED,cb.getState());
    }
    @Test void fullBulkheadFailsFastWithoutCallingDependencyOrCountingOutage() {
        var calls=new AtomicInteger();
        var f=fixture(c->{calls.incrementAndGet();return new ApiResponse<>(200,"ok",principal());});
        for(int i=0;i<4;i++) assertTrue(f.bulkhead.tryAcquirePermission());
        try {
            assertThrows(AuthUnavailableException.class,()->f.facade.verify(command()));
            assertEquals(0,calls.get());
        } finally { for(int i=0;i<4;i++) f.bulkhead.releasePermission(); }
    }
    @Test void malformedSuccessfulResponseIsAnOutage() {
        var f=fixture(c->new ApiResponse<>(200,"ok",new AdminPrincipal(7L,"learner","member",1L)));
        assertThrows(AuthUnavailableException.class,()->f.facade.verify(command()));
        assertEquals(1,f.circuits.circuitBreaker("adminAccount").getMetrics().getNumberOfFailedCalls());
    }
    @Test void slowSuccessfulCallIsMeasuredSeparatelyFromFailure() {
        var f=fixture(c->{java.util.concurrent.locks.LockSupport.parkNanos(java.time.Duration.ofMillis(1600).toNanos());return new ApiResponse<>(200,"ok",principal());});
        assertEquals(7L,f.facade.verify(command()).id());
        var metrics=f.circuits.circuitBreaker("adminAccount").getMetrics();
        assertEquals(1,metrics.getNumberOfSlowCalls());
        assertEquals(0,metrics.getNumberOfFailedCalls());
    }
    @Test void unavailableDependencyNeverReachesSessionLogin() {
        var f=fixture(c->{throw new AuthUnavailableException();});
        var loginCalls=new AtomicInteger();
        var sessions=new StpLogic("r14-test") {
            @Override public void login(Object id) { loginCalls.incrementAndGet(); }
        };
        assertThrows(AuthUnavailableException.class,()->new AuthSessionService(f.facade,sessions).login(command()));
        assertEquals(0,loginCalls.get());
    }
    @Test void feignTransportBudgetsAndNoAsyncTimeLimiterAreExplicit() throws Exception {
        var properties=new java.util.Properties();
        try(var stream=getClass().getClassLoader().getResourceAsStream("application.properties")){properties.load(stream);}
        assertEquals("1000",properties.getProperty("spring.cloud.openfeign.client.config.mall-admin.connectTimeout"));
        assertEquals("2000",properties.getProperty("spring.cloud.openfeign.client.config.mall-admin.readTimeout"));
        assertEquals("true",properties.getProperty("spring.cloud.circuitbreaker.resilience4j.disable-time-limiter"));
        assertEquals("true",properties.getProperty("spring.cloud.circuitbreaker.resilience4j.disable-thread-pool"));
        assertEquals(feign.Retryer.NEVER_RETRY,new com.yuan.mallauth.client.InternalAccountClientConfig().accountClientRetryer());
        var values=new java.util.LinkedHashMap<String,Object>();
        properties.forEach((key,value)->values.put(key.toString(),value));
        var bound=new org.springframework.boot.context.properties.bind.Binder(
                new org.springframework.boot.context.properties.source.MapConfigurationPropertySource(values))
                .bind("spring.cloud.circuitbreaker.resilience4j",
                    org.springframework.boot.context.properties.bind.Bindable.of(Resilience4JConfigurationProperties.class)).get();
        assertTrue(bound.isDisableThreadPool());assertTrue(bound.isDisableTimeLimiter());
    }
}
