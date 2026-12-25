package com.yuan.mallportal.member.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.web.filter.OncePerRequestFilter;

public class MemberInternalAccessFilter extends OncePerRequestFilter {
    public static final String TRACE_ATTRIBUTE = MemberInternalAccessFilter.class.getName() + ".traceId";
    private final byte[] expected;
    private final ObjectMapper mapper;

    public MemberInternalAccessFilter(String credential, ObjectMapper mapper) {
        if (credential == null || !credential.matches("[A-Za-z0-9_-]{32,256}")) {
            throw new IllegalStateException("会员内部API必须配置有效的MALL_INTERNAL_CREDENTIAL");
        }
        this.expected = credential.getBytes(StandardCharsets.UTF_8);
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incomingTrace = request.getHeader("X-Trace-Id");
        String trace = incomingTrace != null && incomingTrace.matches("[0-9a-fA-F]{32}")
                ? incomingTrace : UUID.randomUUID().toString().replace("-", "");
        request.setAttribute(TRACE_ATTRIBUTE, trace);
        response.setHeader("X-Trace-Id", trace);
        String supplied = request.getHeader("X-Internal-Credential");
        if (supplied == null || !supplied.matches("[A-Za-z0-9_-]{32,256}")
                || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(403);
            response.setCharacterEncoding("UTF-8");
            response.setContentType("application/json");
            mapper.writeValue(response.getWriter(), new MemberInternalResponse<>(403, "内部调用凭据无效", null, trace));
            return;
        }
        chain.doFilter(request, response);
    }
}
