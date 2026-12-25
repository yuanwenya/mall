package com.yuan.mallportal.deployment;
import org.slf4j.MDC;
/** Trace correlation only. Never an identity or authorization credential. */
public final class TraceScope implements AutoCloseable {
    private final String previous;
    private TraceScope(Object value) {
        previous=MDC.get("traceId");
        String trace=value instanceof String text && text.matches("[0-9a-fA-F]{32}")?text:null;
        if(trace==null)MDC.remove("traceId");else MDC.put("traceId",trace);
    }
    public static String current() {
        String trace=MDC.get("traceId");
        return trace!=null&&trace.matches("[0-9a-fA-F]{32}")?trace:null;
    }
    public static TraceScope open(Object value) {return new TraceScope(value);}
    @Override public void close() {
        if(previous==null)MDC.remove("traceId");else MDC.put("traceId",previous);
    }
}
