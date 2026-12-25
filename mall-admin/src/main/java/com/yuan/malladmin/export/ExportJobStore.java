package com.yuan.malladmin.export;

import com.yuan.malladmin.mapper.ExportDao;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Each write is a short local transaction. No file/network operation is enclosed. */
public class ExportJobStore {
    private final ExportDao dao;
    private final ExportSettings settings;
    private final TransactionTemplate tx;
    public ExportJobStore(ExportDao dao, ExportSettings settings, PlatformTransactionManager manager) {
        this.dao = dao; this.settings = settings; this.tx = new TransactionTemplate(manager);
    }
    private <T> T write(Supplier<T> action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Export persistence cannot join an outer transaction");
        }
        return tx.execute(status -> action.get());
    }
    public String create(long owner, String query, String trace) {
        return write(() -> {
            if (dao.lockAdmission() != 1) throw new IllegalStateException("Missing export admission row");
            if (dao.liveCount(owner) >= settings.ownerLimit() || dao.liveCount(null) >= settings.globalLimit()) {
                throw new ExportException(429, "导出任务过多，请等待已有任务结束");
            }
            String id = UUID.randomUUID().toString();
            if (dao.insert(id, owner, query, trace, settings.retentionSeconds(), dao.upperProductId()) != 1) {
                throw new IllegalStateException("Export insert failed");
            }
            return id;
        });
    }
    public ExportJob claim() {
        return write(() -> {
            ExportJob job = dao.selectClaim(settings.maxAttempts());
            if (job == null) return null;
            String token = UUID.randomUUID().toString();
            if (dao.claim(job.id(), token, settings.leaseSeconds(), settings.timeoutSeconds()) != 1) {
                throw new IllegalStateException("Export claim failed");
            }
            return dao.find(job.id());
        });
    }
    public void releaseRejected(ExportJob job) { write(() -> dao.releaseRejected(job.id(), job.token())); }
    public ExportJob pulse(ExportJob job) {
        return write(() -> dao.heartbeat(job.id(), job.token(), settings.leaseSeconds()) == 1
                ? dao.find(job.id()) : null);
    }
    public boolean progress(ExportJob job, long last, long rows) {
        return write(() -> dao.progress(job.id(), job.token(), last, rows, settings.leaseSeconds()) == 1);
    }
    public boolean complete(ExportJob job, ExportFileStore.Artifact file) {
        return write(() -> dao.complete(job.id(), job.token(), file.name(), file.size(), file.sha256()) == 1);
    }
    public boolean stop(ExportJob job, String state, String error) {
        if (!List.of("FAILED", "CANCELLED", "EXPIRED").contains(state)) throw new IllegalArgumentException("Bad terminal state");
        return write(() -> dao.stop(job.id(), job.token(), state, error) == 1);
    }
    public boolean cancel(String id, long owner) { return write(() -> dao.cancel(id, owner) == 1); }
    public void expireAndExhaust() { write(() -> dao.expireAndExhaust(settings.maxAttempts())); }
    public ExportJob find(String id) { return dao.find(id); }
    public ExportJob owned(String id, long owner) { return dao.findOwned(id, owner); }
    public boolean keep(String id, String token, String name) { return dao.keepFile(id, token, name) == 1; }
    public List<ExportRow> page(ExportQuery query, long after, long upper) {
        return dao.page(query, after, upper, settings.batch());
    }
    public String upperJobId() { return dao.upperJobId(); }
    public List<String> cleanupIds(String after, String upper) { return dao.cleanupIds(after, upper); }
}
