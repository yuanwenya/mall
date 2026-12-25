package com.yuan.mallgateway.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallgateway.dto.GatewayErrorResponse;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.timeout.ReadTimeoutException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.PrematureCloseException;

@Component
@Order(-2)
public class GatewayExceptionHandler implements ErrorWebExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GatewayExceptionHandler.class);
    private final ObjectMapper objectMapper;

    public GatewayExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatusCode status = resolveStatus(ex);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(
                    new GatewayErrorResponse(status.value(), message(status.value()), null));
        } catch (JsonProcessingException serializationFailure) {
            log.error("网关错误响应序列化失败，异常类型={}",
                    serializationFailure.getClass().getSimpleName());
            return Mono.error(serializationFailure);
        }

        if (!response.setStatusCode(status)) {
            return Mono.error(ex);
        }
        if (ex instanceof ErrorResponse error) {
            response.getHeaders().putAll(error.getHeaders());
        }
        response.getHeaders().remove(HttpHeaders.CONTENT_LENGTH);
        response.getHeaders().remove(HttpHeaders.CONTENT_ENCODING);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().setCacheControl("no-store");
        log.warn("网关请求失败，HTTP状态={}，异常类型={}",
                status.value(), ex.getClass().getSimpleName());
        return response.writeWith(
                Mono.fromSupplier(() -> response.bufferFactory().wrap(body)));
    }

    private HttpStatusCode resolveStatus(Throwable ex) {
        if (ex instanceof ErrorResponse error) {
            return error.getStatusCode();
        }

        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = ex;
        HttpStatusCode fallback = HttpStatus.INTERNAL_SERVER_ERROR;
        int depth = 0;
        while (current != null && depth++ < 32 && visited.add(current)) {
            if (current instanceof ConnectTimeoutException
                    || current instanceof ReadTimeoutException
                    || current instanceof SocketTimeoutException
                    || current instanceof TimeoutException) {
                return HttpStatus.GATEWAY_TIMEOUT;
            }
            if (current instanceof ConnectException
                    || current instanceof UnknownHostException
                    || current instanceof PrematureCloseException) {
                fallback = HttpStatus.BAD_GATEWAY;
            }
            current = current.getCause();
        }
        return fallback;
    }

    private String message(int status) {
        return switch (status) {
            case 400 -> "请求不符合要求";
            case 404 -> "未找到对应入口";
            case 405 -> "请求方法不支持";
            case 413 -> "请求内容过大";
            case 429 -> "请求过于频繁，请稍后重试";
            case 502 -> "下游服务响应异常";
            case 503 -> "目标服务暂不可用";
            case 504 -> "下游服务响应超时";
            default -> status >= 500 ? "网关暂时无法完成请求" : "请求失败";
        };
    }
}
