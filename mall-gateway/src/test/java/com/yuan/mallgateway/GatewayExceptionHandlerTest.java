package com.yuan.mallgateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallgateway.exception.GatewayExceptionHandler;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.timeout.ReadTimeoutException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.MethodNotAllowedException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class GatewayExceptionHandlerTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final GatewayExceptionHandler handler = new GatewayExceptionHandler(mapper);

    static Stream<Arguments> failures() {
        return Stream.of(
                Arguments.of(new ResponseStatusException(HttpStatus.NOT_FOUND), 404),
                Arguments.of(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE), 503),
                Arguments.of(new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT), 504),
                Arguments.of(new ConnectException("private-host"), 502),
                Arguments.of(new RuntimeException(new ConnectException()), 502),
                Arguments.of(new UnknownHostException("private-host"), 502),
                Arguments.of(new ConnectTimeoutException(), 504),
                Arguments.of(ReadTimeoutException.INSTANCE, 504),
                Arguments.of(new SocketTimeoutException(), 504),
                Arguments.of(new TimeoutException(), 504),
                Arguments.of(new IllegalStateException("private-host"), 500),
                Arguments.of(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "private-host", new ConnectTimeoutException()), 400));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void producesSafeJsonWithMatchingHttpStatus(Throwable failure, int status) throws Exception {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/mall-admin/products/1"));
        handler.handle(exchange, failure).block(Duration.ofSeconds(2));
        assertEquals(status, exchange.getResponse().getStatusCode().value());
        assertEquals(MediaType.APPLICATION_JSON, exchange.getResponse().getHeaders().getContentType());
        assertEquals("no-store", exchange.getResponse().getHeaders().getCacheControl());
        String body = exchange.getResponse().getBodyAsString().block(Duration.ofSeconds(2));
        var json = mapper.readTree(body);
        assertEquals(status, json.get("code").asInt());
        assertTrue(json.get("data").isNull());
        assertFalse(body.contains("private-host"));
    }

    @Test
    void retainsAllowHeaderForMethodNotAllowed() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/unknown"));
        handler.handle(exchange, new MethodNotAllowedException(HttpMethod.POST, Set.of(HttpMethod.GET)))
                .block(Duration.ofSeconds(2));
        assertEquals(405, exchange.getResponse().getStatusCode().value());
        assertEquals(Set.of(HttpMethod.GET), exchange.getResponse().getHeaders().getAllow());
    }

    @Test
    void committedResponseKeepsOriginalFailureAndStatus() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/products/1"));
        exchange.getResponse().setStatusCode(HttpStatus.OK);
        exchange.getResponse().setComplete().block(Duration.ofSeconds(2));
        var original = new IllegalStateException("already committed");
        assertSame(original, assertThrows(IllegalStateException.class,
                () -> handler.handle(exchange, original).block(Duration.ofSeconds(2))));
        assertEquals(HttpStatus.OK, exchange.getResponse().getStatusCode());
    }

    @Test
    void cyclicCauseDoesNotLoopForever() {
        Throwable cyclic = new RuntimeException() {
            @Override
            public synchronized Throwable getCause() { return this; }
        };
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/unknown"));
        handler.handle(exchange, cyclic).block(Duration.ofSeconds(2));
        assertEquals(500, exchange.getResponse().getStatusCode().value());
    }
}
