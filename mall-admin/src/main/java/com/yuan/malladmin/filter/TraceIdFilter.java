package com.yuan.malladmin.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

public class TraceIdFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);
    private static final String ATTRIBUTE = TraceIdFilter.class.getName() + ".traceId";

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Object existing = request.getAttribute(ATTRIBUTE);
        String incoming = request.getHeader("X-Trace-Id");
        String traceId = existing instanceof String value && !value.isBlank()
                ? value : incoming != null && incoming.matches("[0-9a-fA-F]{32}")
                ? incoming : UUID.randomUUID().toString().replace("-", "");
        request.setAttribute(ATTRIBUTE, traceId);
        response.setHeader("X-Trace-Id", traceId);

        String previous = MDC.get("traceId");
        MDC.put("traceId", traceId);
        long started = System.nanoTime();
        boolean completed = false;
        try {
            filterChain.doFilter(request, response);
            completed = true;
        } finally {
            try {
                long durationMs = (System.nanoTime() - started) / 1_000_000;
                if (completed) {
                    log.info("HTTP {} {} dispatch={} status={} durationMs={}",
                            request.getMethod(), request.getRequestURI(),
                            request.getDispatcherType(), response.getStatus(), durationMs);
                } else {
                    // 未处理异常可能尚未被容器转成500，不能将当前默认200记录为成功。
                    log.warn("HTTP {} {} dispatch={} failed before completion durationMs={}",
                            request.getMethod(), request.getRequestURI(),
                            request.getDispatcherType(), durationMs);
                }
            } finally {
                if (previous == null) {
                    MDC.remove("traceId");
                } else {
                    MDC.put("traceId", previous);
                }
            }
        }
    }

    @Override
    protected void doFilterNestedErrorDispatch(HttpServletRequest request,
            HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        doFilterInternal(request, response, filterChain);
    }
}
