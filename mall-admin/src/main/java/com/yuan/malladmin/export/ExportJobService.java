package com.yuan.malladmin.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import org.slf4j.MDC;

public class ExportJobService {
    public record Status(String id,String state,int attempts,long rowsWritten,boolean cancelRequested,String errorCode) {}
    private final ExportJobStore store;
    private final ExportAccess access;
    private final ExportFileStore files;
    private final ExportScheduler scheduler;
    private final ObjectMapper json;
    private final Semaphore downloads=new Semaphore(4);
    public ExportJobService(ExportJobStore store,ExportAccess access,ExportFileStore files,
            ExportScheduler scheduler,ObjectMapper json) {
        this.store=store; this.access=access; this.files=files; this.scheduler=scheduler; this.json=json;
    }
    public String create(ExportQuery query) {
        long owner=access.currentOwner();
        if (query==null) throw new ExportException(400,"导出条件不能为空");
        String trace=MDC.get("traceId");
        if(trace==null || !trace.matches("[0-9a-fA-F]{32}")) trace=UUID.randomUUID().toString().replace("-","");
        try { return store.create(owner,json.writeValueAsString(query),trace); }
        catch(com.fasterxml.jackson.core.JsonProcessingException failure) { throw new IllegalStateException("Export filter serialization failed",failure); }
    }
    private ExportJob owned(String id) {
        long owner=access.currentOwner();
        try { if(!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
        catch(RuntimeException bad) { throw new ExportException(400,"任务ID格式无效"); }
        ExportJob job=store.owned(id,owner);
        if(job==null) throw new ExportException(404,"导出任务不存在");
        return job;
    }
    private Status view(ExportJob job) {
        return new Status(job.id(),job.expired()?"EXPIRED":job.state(),job.attempts(),
                job.rowsWritten(),job.cancelRequested(),job.errorCode());
    }
    public Status status(String id) { return view(owned(id)); }
    public Status cancel(String id) {
        ExportJob job=owned(id);
        if(job.expired()) throw new ExportException(410,"导出任务已过期");
        if("CANCELLED".equals(job.state())) return view(job);
        if(!store.cancel(id,job.ownerId())) throw new ExportException(409,"任务已结束，不能取消");
        scheduler.cancelLocal(id);
        return status(id);
    }
    public record Download(InputStream input,long size,String name) {}
    public Download download(String id) {
        ExportJob job=owned(id);
        if(job.expired() || "EXPIRED".equals(job.state())) throw new ExportException(410,"导出文件已过期");
        if(!"SUCCESS".equals(job.state())) throw new ExportException(409,"导出尚未成功");
        if(!downloads.tryAcquire()) throw new ExportException(503,"同时下载过多，请稍后重试");
        try {
            InputStream input=files.openVerified(job);
            InputStream releasing=new FilterInputStream(input) {
                private boolean closed;
                public synchronized void close() throws IOException {
                    if(!closed) { closed=true; try { super.close(); } finally { downloads.release(); } }
                }
            };
            return new Download(releasing,job.fileSize(),"products-"+job.id()+".csv");
        } catch(IOException|RuntimeException failure) {
            downloads.release();
            throw new ExportException(503,"导出文件不可用，请重新提交任务");
        }
    }
    public java.util.Map<String,Long> metrics() { access.currentOwner(); return scheduler.metrics(); }
}
