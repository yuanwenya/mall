package com.yuan.malladmin.export;

import java.time.*;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Future cancellation is only an interrupt request. Entries stay tracked until the wrapper really exits. */
public class ExportScheduler implements AutoCloseable {
    private static final Logger log=LoggerFactory.getLogger(ExportScheduler.class);
    private final ExportJobStore store;
    private final ExportWorker worker;
    private final ExportFileStore files;
    private final ExportSettings settings;
    private final ThreadPoolExecutor pool;
    private final ExportMetrics metrics;
    private final TaskContextDecorator decorator;
    private final Clock clock;
    private final ConcurrentHashMap<String,Active> active=new ConcurrentHashMap<>();
    private volatile boolean closed;
    private String cleanupAfter="",cleanupUpper;
    private static final class Active {
        final ExportJob job;
        final AtomicReference<String> abort=new AtomicReference<>();
        final AtomicReference<Throwable> failure=new AtomicReference<>();
        final AtomicBoolean entered=new AtomicBoolean();
        volatile boolean executing;
        FutureTask<Void> future;
        Active(ExportJob job) { this.job=job; }
    }
    public ExportScheduler(ExportJobStore store,ExportWorker worker,ExportFileStore files,
            ExportSettings settings,ThreadPoolExecutor pool,ExportMetrics metrics,TaskContextDecorator decorator,Clock clock) {
        this.store=store; this.worker=worker; this.files=files; this.settings=settings;
        this.pool=pool; this.metrics=metrics; this.decorator=decorator; this.clock=clock;
    }
    @Scheduled(scheduler="exportControlScheduler",fixedDelay=1000,initialDelay=10000)
    public void dispatch() {
        if (closed) return;
        for (int i=active.size(); i<settings.max()+settings.queue(); i++) {
            ExportJob job=store.claim();
            if (job==null) return;
            submit(job);
        }
    }
    public void submit(ExportJob job) {
        if (closed) { store.releaseRejected(job); return; }
        Active handle=new Active(job);
        handle.future=new FutureTask<>(()->{
            handle.entered.set(true);
            try { worker.run(job,handle.abort::get); }
            catch (RuntimeException | Error failure) {
                // Future.cancel can hide a later exception from get(); preserve it independently.
                handle.failure.set(failure);
                throw failure;
            }
            return null;
        });
        if (active.putIfAbsent(job.token(),handle)!=null) return;
        Runnable execution=()->{
            handle.executing=true;
            try {
                handle.future.run();
                // Already completed: never block on another task in the same executor.
                if (!handle.future.isCancelled()) handle.future.get();
            } catch (ExecutionException failure) {
                handle.failure.compareAndSet(null,failure.getCause());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                if (handle.failure.get()!=null) {
                    metrics.futureErrors.increment();
                    worker.settle(job,"UNCAUGHT_TASK_ERROR");
                    log.warn("export Future failed job={}",job.id());
                }
                if (!handle.entered.get()) worker.settle(job,
                        handle.abort.get()==null?"INTERRUPTED":handle.abort.get());
                active.remove(job.token(),handle);
                Thread.interrupted(); // Do not leak an interrupt from this attempt into a reused worker.
            }
        };
        try {
            pool.execute(decorator.decorate(
                    new TaskContextDecorator.Context(job.id(),job.ownerId(),job.traceId()),execution));
            metrics.accepted.increment();
        } catch (RejectedExecutionException rejected) {
            active.remove(job.token(),handle);
            metrics.rejected.increment();
            store.releaseRejected(job);
        }
    }
    private void interrupt(Active handle,String reason) {
        handle.abort.compareAndSet(null,reason);
        handle.future.cancel(true);
        // Do not remove or mark CANCELLED here: Future.done is not proof of thread exit.
    }
    public void cancelLocal(String id) {
        active.values().forEach(h->{if(h.job.id().equals(id)) interrupt(h,"CANCELLED");});
    }
    @Scheduled(scheduler="exportControlScheduler",fixedDelay=3000,initialDelay=10000)
    public void maintain() {
        if (closed) return;
        for (Active handle:active.values()) {
            try {
                ExportJob fresh=store.pulse(handle.job);
                if (fresh==null) interrupt(handle,"LEASE_LOST");
                else if (fresh.cancelRequested()) interrupt(handle,"CANCELLED");
                else if (!fresh.deadlineAt().isAfter(LocalDateTime.now(clock))) interrupt(handle,"TIMED_OUT");
            } catch (RuntimeException failure) {
                interrupt(handle,"LEASE_LOST");
                log.warn("export heartbeat failed job={}",handle.job.id());
            }
        }
    }
    @Scheduled(scheduler="exportControlScheduler",fixedDelay=15000,initialDelay=10000)
    public synchronized void cleanup() {
        if (closed) return;
        store.expireAndExhaust();
        if (cleanupUpper==null) cleanupUpper=store.upperJobId();
        var ids=store.cleanupIds(cleanupAfter,cleanupUpper);
        for (String id:ids) {
            try { files.sweepJob(id,c->store.keep(c.jobId(),c.token(),c.name())); }
            catch (Exception failure) { metrics.cleanupErrors.increment(); log.warn("export cleanup deferred job={}",id); }
            cleanupAfter=id;
        }
        if (ids.size()<50 || cleanupAfter.compareTo(cleanupUpper)>=0) { cleanupAfter=""; cleanupUpper=null; }
    }
    public Map<String,Long> metrics() {
        var values=new java.util.LinkedHashMap<>(metrics.snapshot(pool));
        values.put("trackedAttempts",(long)active.size());
        return Map.copyOf(values);
    }
    public void close() {
        closed=true;
        active.values().forEach(h->interrupt(h,"SHUTDOWN"));
        pool.shutdown();
        try { if(!pool.awaitTermination(5,TimeUnit.SECONDS)) pool.shutdownNow(); }
        catch (InterruptedException e) { pool.shutdownNow(); Thread.currentThread().interrupt(); }
        // shutdownNow may remove queued wrappers that will never execute their finally block.
        active.forEach((token,h)->{
            if(!h.executing) { worker.settle(h.job,"SHUTDOWN"); active.remove(token,h); }
        });
    }
}
