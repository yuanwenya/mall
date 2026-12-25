package com.yuan.malladmin.export;

import java.util.Map;
import org.slf4j.MDC;

/** Carries only immutable identity/trace values, never HTTP objects or transactions. */
public final class TaskContextDecorator {
    public record Context(String jobId, long ownerId, String traceId) {}
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    public static Context current() { return CURRENT.get(); }
    public Runnable decorate(Context context, Runnable action) {
        return () -> {
            Context previous = CURRENT.get();
            Map<String,String> previousMdc = MDC.getCopyOfContextMap();
            CURRENT.set(context);
            MDC.put("traceId", context.traceId());
            MDC.put("exportJobId", context.jobId());
            try { action.run(); }
            finally {
                if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
                if (previousMdc == null) MDC.clear(); else MDC.setContextMap(previousMdc);
            }
        };
    }
}
