package com.yuan.mallgateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallgateway.exception.GatewayExceptionHandler;
import com.yuan.mallgateway.filter.TraceIdWebFilter;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import static org.junit.jupiter.api.Assertions.*;

class TraceIdWebFilterTest {
    @Test
    void replacesExternalIdAndKeepsResponseIdEvenWhenDownstreamChangesIt() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/mall-admin/products/1")
                .header("X-Trace-Id", "external-id", "second-id"));
        AtomicReference<String> forwarded = new AtomicReference<>();
        new TraceIdWebFilter().filter(exchange, downstream -> {
            var values = downstream.getRequest().getHeaders().get("X-Trace-Id");
            assertNotNull(values);
            assertEquals(1, values.size());
            forwarded.set(values.get(0));
            downstream.getResponse().getHeaders().set("X-Trace-Id", "other-downstream-id");
            return downstream.getResponse().setComplete();
        }).block();
        assertTrue(forwarded.get().matches("[0-9a-f]{32}"));
        assertEquals(forwarded.get(), exchange.getResponse().getHeaders().getFirst("X-Trace-Id"));
    }

    @Test
    void createsDifferentIdsForIndependentRequests() {
        var first = MockServerWebExchange.from(MockServerHttpRequest.get("/first"));
        var second = MockServerWebExchange.from(MockServerHttpRequest.get("/second"));
        var filter = new TraceIdWebFilter();
        filter.filter(first, next -> next.getResponse().setComplete()).block();
        filter.filter(second, next -> next.getResponse().setComplete()).block();
        assertNotEquals(first.getResponse().getHeaders().getFirst("X-Trace-Id"),
                second.getResponse().getHeaders().getFirst("X-Trace-Id"));
    }

    @Test
    void gatewayErrorResponseRetainsGeneratedId() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/missing"));
        new TraceIdWebFilter().filter(exchange,
                next -> Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)))
                .onErrorResume(error -> new GatewayExceptionHandler(new ObjectMapper()).handle(exchange, error))
                .block();
        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getHeaders().getFirst("X-Trace-Id").matches("[0-9a-f]{32}"));
    }
}
