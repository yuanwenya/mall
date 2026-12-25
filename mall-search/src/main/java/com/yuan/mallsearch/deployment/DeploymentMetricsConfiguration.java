package com.yuan.mallsearch.deployment;
import io.micrometer.core.instrument.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import javax.sql.DataSource;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToLongFunction;

/** Bounded background SQL sampling; a failed sample never fabricates zero backlog. */
@Configuration(proxyBeanMethods=false)
@Profile("docker")
@EnableScheduling
public class DeploymentMetricsConfiguration {
    @Bean(name="r15MetricsScheduler")
    public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler r15MetricsScheduler() {
        var scheduler=new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);scheduler.setThreadNamePrefix("mall-backlog-metrics-");scheduler.setDaemon(true);
        return scheduler;
    }
    @Bean
    public Sampler deploymentBacklogSampler(DataSource source,MeterRegistry registry,
            @Value("${MALL_METRICS_ROLE:none}")String role) {
        var db=new JdbcTemplate(source);db.setQueryTimeout(2);
        return new Sampler(registry,queries(role),sql->Objects.requireNonNull(db.queryForObject(sql,Long.class)),Clock.systemUTC());
    }
    public static Map<String,String> queries(String role) {
        var queries=new LinkedHashMap<String,String>();
        if("none".equals(role))return queries;
        if(!Set.of("admin","cart","search").contains(role))throw new IllegalArgumentException("Invalid metrics role");
        String producer="cart".equals(role)?"mall-portal":"mall-admin";
        queries.put("outbox.pending","SELECT COUNT(*) FROM outbox_event WHERE producer='"+producer+"' AND state IN ('NEW','RETRY','PROCESSING')");
        queries.put("outbox.dead","SELECT COUNT(*) FROM outbox_event WHERE producer='"+producer+"' AND state='DEAD'");
        queries.put("outbox.oldest.seconds","SELECT COALESCE(GREATEST(0,TIMESTAMPDIFF(SECOND,MIN(created_at),UTC_TIMESTAMP(3))),0) FROM outbox_event WHERE producer='"+producer+"' AND state IN ('NEW','RETRY','PROCESSING')");
        if("cart".equals(role)) {
            queries.put("inbox.retry","SELECT COUNT(*) FROM inbox_failure WHERE state IN ('RETRY','PROCESSING')");
            queries.put("inbox.dead","SELECT COUNT(*) FROM inbox_failure WHERE state='DEAD'");
            queries.put("order.expired","SELECT COUNT(*) FROM oms_order WHERE status=0 AND expire_at<=UTC_TIMESTAMP(3)");
            queries.put("refund.pending","SELECT COUNT(*) FROM payment_refund_task WHERE state<>'DONE'");
        }
        if("search".equals(role)) {
            queries.put("search.pending","SELECT COUNT(*) FROM search_projection_task WHERE state<>'DONE'");
            queries.put("search.dead","SELECT COUNT(*) FROM search_projection_task WHERE state='DEAD'");
            queries.put("search.version.gap","SELECT COALESCE(MAX(GREATEST(0,requested_version-applied_version)),0) FROM search_projection_task");
        }
        return Map.copyOf(queries);
    }
    public static final class Sampler {
        private final Map<String,String> queries;
        private final ToLongFunction<String> reader;
        private final Clock clock;
        private final Map<String,AtomicLong> values=new LinkedHashMap<>();
        private final AtomicLong up=new AtomicLong(),lastSuccess=new AtomicLong();
        private final Counter errors;
        public Sampler(MeterRegistry registry,Map<String,String> queries,ToLongFunction<String> reader,Clock clock) {
            this.queries=queries;this.reader=reader;this.clock=clock;
            if(queries.isEmpty()){errors=null;return;}
            queries.keySet().forEach(name->{var value=new AtomicLong(-1);values.put(name,value);Gauge.builder("mall.backlog."+name,value,AtomicLong::get).register(registry);});
            Gauge.builder("mall.backlog.sample.up",up,AtomicLong::get).register(registry);
            Gauge.builder("mall.backlog.sample.age.seconds",()->lastSuccess.get()==0?-1:Math.max(0,clock.instant().getEpochSecond()-lastSuccess.get())).register(registry);
            errors=registry.counter("mall.backlog.sample.errors");
        }
        @Scheduled(scheduler="r15MetricsScheduler",fixedDelay=15000,initialDelay=30000)
        public void tick() {
            if(queries.isEmpty())return;
            try {
                var next=new LinkedHashMap<String,Long>();
                queries.forEach((name,sql)->next.put(name,reader.applyAsLong(sql)));
                next.forEach((name,value)->values.get(name).set(value));
                lastSuccess.set(clock.instant().getEpochSecond());up.set(1);
            } catch(RuntimeException failure) {up.set(0);errors.increment();}
        }
    }
}
