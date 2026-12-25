package com.yuan.malladmin.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.mapper.*;
import com.yuan.malladmin.service.AdminPermissionService;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;

/** Explicit bounded executor: @Async/commonPool are intentionally not used by this workflow. */
@Configuration(proxyBeanMethods=false)
@EnableScheduling
@ConditionalOnProperty(name="mall.export.enabled",havingValue="true")
public class StatisticsExecutorConfig {
    private static int value(Environment e,String key,int fallback) {
        return e.getProperty("mall.export."+key,Integer.class,fallback);
    }
    @Bean public ExportSettings exportSettings(Environment e) {
        return new ExportSettings(value(e,"core",2),value(e,"max",4),value(e,"queue",8),
                value(e,"batch",200),value(e,"max-rows",100000),value(e,"max-bytes",50*1024*1024),
                value(e,"lease-seconds",30),value(e,"timeout-seconds",120),value(e,"retention-seconds",3600),
                value(e,"owner-limit",3),value(e,"global-limit",50),value(e,"max-attempts",3),
                Path.of(e.getProperty("mall.export.directory","./var/exports")));
    }
    public static ThreadPoolExecutor newPool(ExportSettings settings) {
        var sequence=new AtomicInteger();
        return new ThreadPoolExecutor(settings.core(),settings.max(),30,TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(settings.queue()),r->{
                    var thread=new Thread(r,"mall-export-"+sequence.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                },new ThreadPoolExecutor.AbortPolicy());
    }
    @Bean(name="statisticsExecutor",destroyMethod="shutdown")
    public ThreadPoolExecutor statisticsExecutor(ExportSettings settings) { return newPool(settings); }
    @Bean(name="exportControlScheduler")
    public ThreadPoolTaskScheduler exportControlScheduler() {
        var scheduler=new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2); scheduler.setThreadNamePrefix("mall-export-control-");
        scheduler.setDaemon(true); scheduler.setWaitForTasksToCompleteOnShutdown(false);
        return scheduler;
    }
    /** Keep existing unqualified cache jobs off the export control scheduler. */
    @Bean(name="taskScheduler")
    @ConditionalOnMissingBean(name="taskScheduler")
    public ThreadPoolTaskScheduler existingJobScheduler() {
        var scheduler=new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1); scheduler.setThreadNamePrefix("mall-admin-existing-job-");
        scheduler.setDaemon(true);
        return scheduler;
    }
    @Bean public Clock exportClock() { return Clock.systemUTC(); }
    @Bean public ExportMetrics exportMetrics() { return new ExportMetrics(); }
    @Bean public TaskContextDecorator taskContextDecorator() { return new TaskContextDecorator(); }
    @Bean public ExportFileStore exportFileStore(ExportSettings settings) throws IOException {
        return new ExportFileStore(settings.directory(),settings.maxBytes());
    }
    @Bean public ExportAccess exportAccess(AdminPermissionService p,AdminAccountMapper m) { return new AdminExportAccess(p,m); }
    @Bean public ExportJobStore exportJobStore(ExportDao d,ExportSettings s,PlatformTransactionManager manager) {
        return new ExportJobStore(d,s,manager);
    }
    @Bean public ExportWorker exportWorker(ExportJobStore store,ExportFileStore files,ExportSettings settings,
            ExportAccess access,ObjectMapper json,ExportMetrics metrics,@Qualifier("exportClock") Clock clock) {
        return new ExportWorker(store,files,settings,access,json,metrics,clock);
    }
    @Bean(destroyMethod="close")
    public ExportScheduler exportScheduler(ExportJobStore store,ExportWorker worker,ExportFileStore files,
            ExportSettings settings,@Qualifier("statisticsExecutor") ThreadPoolExecutor pool,
            ExportMetrics metrics,TaskContextDecorator decorator,@Qualifier("exportClock") Clock clock) {
        return new ExportScheduler(store,worker,files,settings,pool,metrics,decorator,clock);
    }
    @Bean public ExportJobService exportJobService(ExportJobStore store,ExportAccess access,ExportFileStore files,
            ExportScheduler scheduler,ObjectMapper json) {
        return new ExportJobService(store,access,files,scheduler,json);
    }
}
