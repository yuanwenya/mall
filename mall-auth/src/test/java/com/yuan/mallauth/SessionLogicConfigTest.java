package com.yuan.mallauth;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallauth.client.AdminAccountClient;
import com.yuan.mallauth.config.AdminSessionConfig;
import com.yuan.mallauth.config.MemberSessionConfig;
import com.yuan.mallauth.service.AuthSessionService;
import com.yuan.mallauth.protection.AccountDependencyFacade;
import com.yuan.mallauth.protection.AccountProtectionConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class SessionLogicConfigTest {
    @Test
    void wiresTwoLoginTypesAndKeepsAdminAsTheDefault() {
        try (var context = new AnnotationConfigApplicationContext()) {
            // Bean wiring only: this test does not run Spring Boot ApplicationRunner or log in.
            context.registerBean(SaTokenDao.class, SaTokenDaoDefaultImpl::new);
            context.registerBean(AdminAccountClient.class,
                    () -> command -> { throw new AssertionError("must not call remote account service"); });
            context.registerBean(MeterRegistry.class, SimpleMeterRegistry::new);
            context.registerBean(Resilience4JCircuitBreakerFactory.class,
                    () -> AccountDependencyFacadeTest.factory(CircuitBreakerRegistry.ofDefaults()));
            context.register(AccountProtectionConfig.class, AccountDependencyFacade.class,
                    AdminSessionConfig.class, MemberSessionConfig.class, AuthSessionService.class);
            context.refresh();
            var admin = context.getBean("adminStpLogic", StpLogic.class);
            var member = context.getBean("memberStpLogic", StpLogic.class);
            assertEquals("admin", admin.getLoginType());
            assertEquals("member", member.getLoginType());
            assertNotSame(admin, member);
            assertSame(admin, context.getBean(StpLogic.class));
            assertNotNull(context.getBean(AuthSessionService.class));
        }
    }
}
