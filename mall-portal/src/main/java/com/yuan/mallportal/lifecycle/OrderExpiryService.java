package com.yuan.mallportal.lifecycle;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Bounded rotating keyset scan. MySQL order state is the durable source of work. */
public class OrderExpiryService {
    private static final Logger log = LoggerFactory.getLogger(OrderExpiryService.class);
    private final OrderLifecycleMapper mapper;
    private final OrderCancelTxService cancel;
    private final Clock clock;
    private final ExpiryScanSettings settings;
    private final AtomicBoolean running = new AtomicBoolean();
    private record ScanProgress(LocalDateTime cutoff, long upperId, ExpiredOrderCandidate cursor) {}
    private volatile ScanProgress resume;
    private volatile ExpiryScanReport lastReport;

    public OrderExpiryService(OrderLifecycleMapper m, OrderCancelTxService c, Clock clock) {
        this(m, c, clock, ExpiryScanSettings.defaults());
    }
    public OrderExpiryService(OrderLifecycleMapper m, OrderCancelTxService c, Clock clock, ExpiryScanSettings s) {
        mapper = Objects.requireNonNull(m); cancel = Objects.requireNonNull(c);
        this.clock = Objects.requireNonNull(clock); settings = Objects.requireNonNull(s);
    }
    /** Compatibility entry; counts actual CANCELLED results rather than all non-throwing calls. */
    public int scan() { return scanWindow().cancelled(); }
    public ExpiryScanReport lastReport() { return lastReport; }

    public ExpiryScanReport scanWindow() {
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Expiry scan must not own an outer transaction");
        var cutoff = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
        String runId = UUID.randomUUID().toString();
        if (!running.compareAndSet(false, true))
            return new ExpiryScanReport(runId, settings.instanceId(), cutoff, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, false, true);
        long upper = 0;
        int pages = 0, examined = 0, cancelled = 0, already = 0, skipped = 0, notDue = 0, missing = 0, failed = 0;
        boolean more = false, aborted = false;
        var progress = resume;
        ExpiredOrderCandidate cursor = progress == null ? null : progress.cursor();
        if (progress != null) { cutoff = progress.cutoff(); upper = progress.upperId(); }
        ExpiryScanReport report;
        try {
            if (progress == null) upper = mapper.maxOrderId();
            if (upper < 0) throw new IllegalStateException("Invalid order watermark");
            while (upper > 0 && pages < settings.maxPages()) {
                var rows = mapper.expiredPage(cutoff, upper, cursor == null ? null : cursor.expireAt(),
                        cursor == null ? 0 : cursor.id(), settings.pageSize());
                validatePage(rows, cursor, cutoff, upper);
                if (rows.isEmpty()) break;
                pages++;
                for (var row : rows) {
                    examined++;
                    try {
                        var result = cancel.cancelExpired(row.id());
                        if (result == null || result.orderId() != row.id()) throw new IllegalStateException("Invalid cancel result");
                        switch (result.outcome()) {
                            case "CANCELLED" -> cancelled++;
                            case "ALREADY_CANCELLED" -> already++;
                            case "SKIPPED" -> skipped++;
                            case "NOT_DUE" -> notDue++;
                            default -> throw new IllegalStateException("Unknown cancellation outcome");
                        }
                    } catch (OrderNotFoundException gone) { missing++; }
                    catch (RuntimeException failure) {
                        failed++;
                        log.warn("expiryOrderFailed instance={} run={} order={} type={}",
                                settings.instanceId(), runId, row.id(), failure.getClass().getSimpleName());
                    }
                    // Even failed candidates advance the cursor; they are revisited after a full pass.
                    cursor = row;
                }
                if (rows.size() < settings.pageSize()) break;
            }
            more = upper > 0 && mapper.hasExpiredAfter(cutoff, upper,
                    cursor == null ? null : cursor.expireAt(), cursor == null ? 0 : cursor.id());
            resume = more ? new ScanProgress(cutoff, upper, cursor) : null;
        } catch (RuntimeException failure) {
            aborted = true; resume = upper > 0 ? new ScanProgress(cutoff, upper, cursor) : null;
            log.error("expiryScanAborted instance={} run={} type={}", settings.instanceId(), runId, failure.getClass().getSimpleName());
        } finally {
            report = new ExpiryScanReport(runId, settings.instanceId(), cutoff, upper, pages, examined,
                    cancelled, already, skipped, notDue, missing, failed, more, aborted, false);
            lastReport = report;
            log.info("expiryScan instance={} run={} pages={} examined={} cancelled={} already={} skipped={} notDue={} missing={} failed={} more={} aborted={}",
                    settings.instanceId(), runId, pages, examined, cancelled, already, skipped, notDue, missing, failed, more, aborted);
            running.set(false);
        }
        return report;
    }

    private void validatePage(List<ExpiredOrderCandidate> rows, ExpiredOrderCandidate cursor, LocalDateTime cutoff, long upper) {
        if (rows == null || rows.size() > settings.pageSize()) throw new IllegalStateException("Invalid expiry page");
        var previous = cursor;
        for (var row : rows) {
            if (row == null || row.id() <= 0 || row.id() > upper || row.expireAt() == null
                    || row.expireAt().isAfter(cutoff) || !after(row, previous))
                throw new IllegalStateException("Expiry page did not advance");
            previous = row;
        }
    }
    private static boolean after(ExpiredOrderCandidate row, ExpiredOrderCandidate previous) {
        return previous == null || row.expireAt().isAfter(previous.expireAt())
                || row.expireAt().equals(previous.expireAt()) && row.id() > previous.id();
    }
}
