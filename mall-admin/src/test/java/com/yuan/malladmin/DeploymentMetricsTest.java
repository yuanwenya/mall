package com.yuan.malladmin;

import com.yuan.malladmin.deployment.DeploymentMetricsConfiguration;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.*;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeploymentMetricsTest {
    @Test void samplesInBackgroundAndNeverQueriesOnScrape() {
        var registry=new SimpleMeterRegistry();
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var sampler=new DeploymentMetricsConfiguration.Sampler(registry,Map.of("outbox.pending","sql"),s->{calls.incrementAndGet();return 5;},Clock.systemUTC());
        assertEquals(-1,registry.get("mall.backlog.outbox.pending").gauge().value());
        sampler.tick();
        assertEquals(5,registry.get("mall.backlog.outbox.pending").gauge().value());
        assertEquals(5,registry.get("mall.backlog.outbox.pending").gauge().value());
        assertEquals(1,calls.get());
    }
    @Test void failureRetainsOldValuesButMarksSampleDown() {
        var registry=new SimpleMeterRegistry();var fail=new AtomicBoolean();
        var sampler=new DeploymentMetricsConfiguration.Sampler(registry,Map.of("outbox.pending","sql"),s->{if(fail.get())throw new IllegalStateException();return 8;},Clock.systemUTC());
        sampler.tick();fail.set(true);sampler.tick();
        assertEquals(8,registry.get("mall.backlog.outbox.pending").gauge().value());
        assertEquals(0,registry.get("mall.backlog.sample.up").gauge().value());
        assertEquals(1,registry.get("mall.backlog.sample.errors").counter().count());
    }
    @Test void noRolePublishesNoMisleadingSamplerHealth() {
        var registry=new SimpleMeterRegistry();
        var sampler=new DeploymentMetricsConfiguration.Sampler(registry,Map.of(),s->{fail("must not query");return 0;},Clock.systemUTC());
        sampler.tick();assertTrue(registry.getMeters().isEmpty());
    }
    @Test void rolesAreClosedAndMatchRealTables() {
        assertThrows(IllegalArgumentException.class,()->DeploymentMetricsConfiguration.queries("untrusted'role"));
        assertTrue(DeploymentMetricsConfiguration.queries("cart").containsKey("refund.pending"));
        assertTrue(DeploymentMetricsConfiguration.queries("search").containsKey("search.version.gap"));
        assertTrue(DeploymentMetricsConfiguration.queries("none").isEmpty());
    }
}
