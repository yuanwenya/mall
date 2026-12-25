package com.yuan.mallcartwriteapi.filter;

import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.web.filter.OncePerRequestFilter;

/** Public portal requests registered in the API configuration get trace IDs. */
public class CartTraceIdFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String incoming = request.getHeader("X-Trace-Id");
        String trace = incoming != null && incoming.matches("[0-9a-fA-F]{32}")
                ? incoming : UUID.randomUUID().toString().replace("-", "");
        request.setAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE, trace);
        response.setHeader("X-Trace-Id", trace);
        try (var scope = com.yuan.mallportal.deployment.TraceScope.open(trace)) {
            chain.doFilter(request, response);
        }
    }
}
