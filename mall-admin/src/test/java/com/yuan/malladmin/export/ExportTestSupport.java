package com.yuan.malladmin.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

final class ExportTestSupport {
    static final Clock CLOCK=Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"),ZoneOffset.UTC);
    static ExportSettings settings(Path path) { return new ExportSettings(1,1,1,2,100,1024*1024,30,60,3600,3,50,3,path); }
    static ExportJob job() {
        return new ExportJob(UUID.randomUUID().toString(),1,"{\"keyword\":\"\"}","a".repeat(32),"RUNNING",1,
                UUID.randomUUID().toString(),100,0,0,false,LocalDateTime.now(CLOCK).plusSeconds(60),
                LocalDateTime.now(CLOCK).plusSeconds(30),LocalDateTime.now(CLOCK).plusHours(1),null,null,null,null,false);
    }
    static ExportJob replace(ExportJob j,String state,boolean cancel,long rows,String name,Long size,String sha,String error,String token,boolean expired) {
        return new ExportJob(j.id(),j.ownerId(),j.filterJson(),j.traceId(),state,j.attempts(),token,j.upperId(),
                j.lastId(),rows,cancel,j.deadlineAt(),j.leaseUntil(),j.expiresAt(),name,size,sha,error,expired);
    }
    static ExportRow row(long id,String name) { return new ExportRow(id,name,2,1L,new BigDecimal("749.00"),1,4); }
    static class Access implements ExportAccess {
        long owner=1;
        boolean allowed=true;
        Runnable onCheck=()->{};
        public long currentOwner() { if(!allowed) throw new ExportException(403,"denied"); return owner; }
        public boolean mayRun(long id) { onCheck.run(); return allowed; }
    }
    static class Store extends ExportJobStore {
        volatile ExportJob job;
        List<ExportRow> data=List.of(row(1,"学习手机"),row(2,"手机B"),row(3,"手机C"));
        Runnable onPage=()->{};
        Runnable onStop=()->{};
        boolean unknownAfterCommit,loseAtComplete;
        int releases,progresses;
        Store(ExportSettings settings) { super(null,settings,null); job=ExportTestSupport.job(); }
        public ExportJob find(String id) { return job.id().equals(id)?job:null; }
        public ExportJob owned(String id,long owner) { return job.ownerId()==owner?find(id):null; }
        public String create(long owner,String query,String trace) {
            job=replace(job,"NEW",false,0,null,null,null,null,job.token(),false);
            return job.id();
        }
        public ExportJob claim() { return null; }
        public List<ExportRow> page(ExportQuery q,long after,long upper) {
            onPage.run(); return data.stream().filter(r->r.id()>after&&r.id()<=upper).limit(2).toList();
        }
        public boolean progress(ExportJob task,long last,long rows) {
            if(!matches(task)||job.cancelRequested()) return false;
            progresses++; job=replace(job,"RUNNING",false,rows,null,null,null,null,job.token(),false); return true;
        }
        boolean matches(ExportJob task) { return task.token().equals(job.token())&&"RUNNING".equals(job.state()); }
        public boolean complete(ExportJob task,ExportFileStore.Artifact file) {
            if(loseAtComplete) { job=replace(job,"RUNNING",false,0,null,null,null,null,UUID.randomUUID().toString(),false); return false; }
            if(!matches(task)||job.cancelRequested()) return false;
            job=replace(job,"SUCCESS",false,job.rowsWritten(),file.name(),file.size(),file.sha256(),null,job.token(),false);
            if(unknownAfterCommit) throw new IllegalStateException("lost commit response");
            return true;
        }
        public boolean stop(ExportJob task,String state,String code) {
            if(!matches(task)) return false;
            onStop.run();
            job=replace(job,state,job.cancelRequested(),job.rowsWritten(),null,null,null,code,job.token(),job.expired()); return true;
        }
        public void releaseRejected(ExportJob task) {
            if(matches(task)) { releases++; job=replace(job,"NEW",false,0,null,null,null,null,null,false); }
        }
        public ExportJob pulse(ExportJob task) { return matches(task)?job:null; }
        public boolean cancel(String id,long owner) {
            if(owned(id,owner)==null||!List.of("NEW","RUNNING").contains(job.state())) return false;
            job=replace(job,"NEW".equals(job.state())?"CANCELLED":"RUNNING",true,job.rowsWritten(),
                    null,null,null,null,job.token(),false); return true;
        }
        public void expireAndExhaust() {}
        public String upperJobId() { return job.id(); }
        public List<String> cleanupIds(String after,String upper) { return after.isEmpty()?List.of(job.id()):List.of(); }
        public boolean keep(String id,String token,String name) {
            return !job.expired() && (("RUNNING".equals(job.state())&&token.equals(job.token()))
                    ||("SUCCESS".equals(job.state())&&name.equals(job.fileName())));
        }
    }
    static class Harness implements AutoCloseable {
        final ExportSettings settings; final Store store; final Access access=new Access();
        final ExportMetrics metrics=new ExportMetrics(); final ExportFileStore files;
        final ThreadPoolExecutor pool; final ExportWorker worker; final ExportScheduler scheduler; final ExportJobService service;
        Harness(Path path)throws Exception { this(settings(path)); }
        Harness(ExportSettings settings)throws Exception {
            this.settings=settings;store=new Store(settings);files=new ExportFileStore(settings.directory(),settings.maxBytes());
            pool=StatisticsExecutorConfig.newPool(settings);
            worker=new ExportWorker(store,files,settings,access,new ObjectMapper(),metrics,CLOCK);
            scheduler=new ExportScheduler(store,worker,files,settings,pool,metrics,new TaskContextDecorator(),CLOCK);
            service=new ExportJobService(store,access,files,scheduler,new ObjectMapper());
        }
        public void close() { scheduler.close(); }
    }
    static void until(java.util.function.BooleanSupplier condition)throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(!condition.getAsBoolean()) { if(System.nanoTime()>end) throw new AssertionError("condition timed out"); Thread.sleep(5); }
    }
}
