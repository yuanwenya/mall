package com.yuan.mallauth.protection;

import com.yuan.mallauth.client.AdminAccountClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.AdminLoginCommand;
import com.yuan.mallauth.dto.AdminPrincipal;
import com.yuan.mallauth.exception.AuthUnavailableException;
import com.yuan.mallauth.exception.LoginRejectedException;
import feign.FeignException;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.stereotype.Service;

/** The protected boundary ends before Sa-Token/Redis session creation. Never logs credentials. */
@Service
public class AccountDependencyFacade {
    private final AdminAccountClient client;
    private final CircuitBreaker circuit;
    private final Bulkhead bulkhead;
    private final MeterRegistry meters;

    public AccountDependencyFacade(AdminAccountClient client,
            Resilience4JCircuitBreakerFactory factory, Bulkhead accountBulkhead, MeterRegistry meters) {
        this.client = client;
        this.circuit = factory.create("adminAccount");
        this.bulkhead = accountBulkhead;
        this.meters = meters;
    }

    public AdminPrincipal verify(AdminLoginCommand command) {
        try {
            return bulkhead.executeSupplier(() -> circuit.run(() -> verifyRemote(command), failure -> {
                if (failure instanceof LoginRejectedException rejected) throw rejected;
                meters.counter("mall.auth.account.unavailable").increment();
                throw new AuthUnavailableException();
            }));
        } catch (BulkheadFullException full) {
            meters.counter("mall.auth.account.rejected").increment();
            throw new AuthUnavailableException();
        }
    }

    private AdminPrincipal verifyRemote(AdminLoginCommand command) {
        ApiResponse<AdminPrincipal> result;
        try {
            result = client.verify(command);
        } catch (FeignException failure) {
            if (failure.status() == 401) throw new LoginRejectedException();
            throw new AuthUnavailableException();
        }
        if (result != null && result.getCode() == 401) throw new LoginRejectedException();
        AdminPrincipal principal = result == null ? null : result.getData();
        if (result == null || result.getCode() != 200 || principal == null
                || principal.id() == null || principal.id() <= 0
                || principal.username() == null || principal.username().isBlank()
                || !"admin".equals(principal.loginType())
                || principal.authzVersion() == null || principal.authzVersion() < 0) {
            throw new AuthUnavailableException();
        }
        return principal;
    }
}
