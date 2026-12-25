package com.yuan.mallgateway;

import com.yuan.mallgateway.protection.ClientSourceKeyResolver;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class R15ProxySourceTest {
    private MockServerWebExchange request(String peer,String client) {
        return MockServerWebExchange.from(MockServerHttpRequest.post("/mall-auth/auth/admin/login")
                .remoteAddress(new InetSocketAddress(peer,12345)).header("X-Mall-Client-IP",client));
    }
    @Test void onlyPinnedProxyCanSupplyClientAddress() {
        var resolver=new ClientSourceKeyResolver("172.31.240.10");
        assertEquals("source:203.0.113.7",resolver.resolve(request("172.31.240.10","203.0.113.7")).block());
    }
    @Test void ordinaryPeerCannotSpoofAddress() {
        var resolver=new ClientSourceKeyResolver("172.31.240.10");
        assertEquals("source:127.0.0.1",resolver.resolve(request("127.0.0.1","203.0.113.7")).block());
    }
    @Test void malformedAddressFromTrustedProxyFailsClosed() {
        assertThrows(ResponseStatusException.class,()->new ClientSourceKeyResolver("172.31.240.10")
                .resolve(request("172.31.240.10","attacker.example")).block());
    }
    @Test void defaultRemainsSocketOnly() {
        assertEquals("source:127.0.0.1",new ClientSourceKeyResolver().resolve(request("127.0.0.1","203.0.113.7")).block());
    }
    @Test void trustedProxyMustBeFixedLiteralNotHostnameOrWildcard() {
        assertThrows(IllegalArgumentException.class,()->new ClientSourceKeyResolver("nginx"));
        assertThrows(IllegalArgumentException.class,()->new ClientSourceKeyResolver("*"));
    }
    @Test void duplicateProxyHeadersAreRejected() {
        var e=MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .remoteAddress(new InetSocketAddress("172.31.240.10",1234))
                .header("X-Mall-Client-IP","203.0.113.7","203.0.113.8"));
        assertThrows(ResponseStatusException.class,()->new ClientSourceKeyResolver("172.31.240.10").resolve(e).block());
    }
}
