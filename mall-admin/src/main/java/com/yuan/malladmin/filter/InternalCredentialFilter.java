package com.yuan.malladmin.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.common.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

public class InternalCredentialFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(InternalCredentialFilter.class);
    public static final String HEADER = "X-Internal-Credential";
    private final byte[] expected;
    private final ObjectMapper objectMapper;

    public InternalCredentialFilter(String credential, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.expected = credential != null && credential.matches("[A-Za-z0-9_-]{32,256}")
                ? credential.getBytes(StandardCharsets.UTF_8) : null;
        if (expected == null) {
            log.warn("内部接口凭据未有效配置，内部接口将返回503");
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (expected == null) {
            reject(response, 503, "内部接口暂不可用");
            return;
        }
        String supplied = request.getHeader(HEADER);
        if (supplied == null || supplied.length() > 256
                || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
            reject(response, 403, "无权访问内部接口");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ApiResponse<>(status, message, null));
    }
}
