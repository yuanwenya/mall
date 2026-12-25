package com.yuan.malladmin.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.HexFormat;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExportWorker {
    private static final Logger log = LoggerFactory.getLogger(ExportWorker.class);
    private final ExportJobStore store;
    private final ExportFileStore files;
    private final ExportSettings settings;
    private final ExportAccess access;
    private final ObjectMapper json;
    private final ExportMetrics metrics;
    private final Clock clock;

    public ExportWorker(ExportJobStore store, ExportFileStore files, ExportSettings settings,
            ExportAccess access, ObjectMapper json, ExportMetrics metrics, Clock clock) {
        this.store=store; this.files=files; this.settings=settings; this.access=access;
        this.json=json; this.metrics=metrics; this.clock=clock;
    }
    private static final class Stopped extends RuntimeException {
        final String code;
        Stopped(String code) { this.code=code; }
    }
    private void check(ExportJob job, Supplier<String> abort) {
        if (abort.get()!=null) throw new Stopped(abort.get());
        if (Thread.currentThread().isInterrupted()) throw new Stopped("INTERRUPTED");
        ExportJob current=store.find(job.id());
        if (current==null || !job.token().equals(current.token()) || !"RUNNING".equals(current.state())) {
            throw new Stopped("LEASE_LOST");
        }
        if (current.cancelRequested()) throw new Stopped("CANCELLED");
        if (current.expired()) throw new Stopped("EXPIRED");
        if (!current.deadlineAt().isAfter(LocalDateTime.now(clock))) throw new Stopped("TIMED_OUT");
        if (!access.mayRun(job.ownerId())) throw new Stopped("ACCESS_REVOKED");
    }
    public void run(ExportJob job, Supplier<String> abort) {
        metrics.started.increment();
        String outcome=execute(job,abort);
        // Business execution has returned and file handles are closed before reporting a stopped state.
        if (outcome!=null) settle(job,outcome);
    }
    private String execute(ExportJob job, Supplier<String> abort) {
        try {
            check(job,abort);
            ExportQuery query=json.readValue(job.filterJson(),ExportQuery.class);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            long rows=0, last=0;
            LimitedOutputStream output;
            try (var raw=files.temporary(job);
                 var hashed=new DigestOutputStream(new BufferedOutputStream(raw),digest)) {
                output=new LimitedOutputStream(hashed,settings.maxBytes());
                output.write(("\uFEFFid,name,categoryId,brandId,minPrice,publishStatus,version\r\n")
                        .getBytes(StandardCharsets.UTF_8));
                while (true) {
                    check(job,abort);
                    var batch=store.page(query,last,job.upperId());
                    if (batch.isEmpty()) break;
                    for (ExportRow row:batch) {
                        if (row.id()<=last || row.id()>job.upperId()) throw new IllegalStateException("Invalid export cursor");
                        if (++rows>settings.maxRows()) throw new Stopped("ROW_LIMIT");
                        output.write(ExportFileStore.csv(row).getBytes(StandardCharsets.UTF_8));
                        last=row.id();
                    }
                    if (!store.progress(job,last,rows)) {
                        check(job,abort);
                        throw new Stopped("LEASE_LOST");
                    }
                }
                output.flush();
            }
            check(job,abort);
            var artifact=files.publish(job,output.count,HexFormat.of().formatHex(digest.digest()));
            // A committed SUCCESS response can be lost. Published candidates are NEVER blindly deleted here.
            // The janitor checks fresh DB state before deleting any candidate, including unknown outcomes.
            if (!store.complete(job,artifact)) {
                check(job,abort);
                throw new Stopped("LEASE_LOST");
            }
            metrics.succeeded.increment();
            return null;
        } catch (Stopped stopped) {
            return stopped.code;
        } catch (Exception failure) {
            log.warn("export failed job={} type={}",job.id(),failure.getClass().getSimpleName());
            return "EXPORT_FAILED";
        } finally {
            try { files.remove(files.base(job)+".part"); }
            catch (IOException failure) { metrics.cleanupErrors.increment(); }
        }
    }
    public void settle(ExportJob job,String code) {
        try {
            if ("SHUTDOWN".equals(code)) { store.releaseRejected(job); return; }
            String state="CANCELLED".equals(code)?"CANCELLED":"EXPIRED".equals(code)?"EXPIRED":"FAILED";
            if (store.stop(job,state,code)) {
                if ("CANCELLED".equals(state)) metrics.cancelled.increment(); else metrics.failed.increment();
            }
        } catch (RuntimeException unavailable) {
            // Lease recovery remains responsible if persistence itself is unavailable.
            log.warn("export outcome unknown job={} type={}",job.id(),unavailable.getClass().getSimpleName());
        }
    }
    static final class LimitedOutputStream extends FilterOutputStream {
        final long limit;
        long count;
        LimitedOutputStream(OutputStream output,long limit) { super(output); this.limit=limit; }
        public void write(int value)throws IOException {
            if (count>=limit) throw new IOException("Export byte limit");
            out.write(value); count++;
        }
        public void write(byte[] bytes,int offset,int length)throws IOException {
            if (length>limit-count) throw new IOException("Export byte limit");
            out.write(bytes,offset,length); count+=length;
        }
    }
}
