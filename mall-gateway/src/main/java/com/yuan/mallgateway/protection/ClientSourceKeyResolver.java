package com.yuan.mallgateway.protection;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;

/** Socket peer by default; only the explicitly pinned R15 proxy may supply X-Mall-Client-IP. */
public final class ClientSourceKeyResolver implements KeyResolver {
    private final String trustedProxy;
    public ClientSourceKeyResolver() { this(""); }
    public ClientSourceKeyResolver(String trustedProxy) {
        if (!trustedProxy.isEmpty() && !io.netty.util.NetUtil.isValidIpV4Address(trustedProxy)) {
            throw new IllegalArgumentException("Trusted proxy must be a fixed IPv4 address");
        }
        this.trustedProxy = trustedProxy;
    }
    public Mono<String> resolve(ServerWebExchange exchange) {
        var peer = exchange.getRequest().getRemoteAddress();
        if (peer == null || peer.getAddress() == null) {
            return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        }
        String address = peer.getAddress().getHostAddress();
        if (address.equals(trustedProxy)) {
            var supplied = exchange.getRequest().getHeaders().get("X-Mall-Client-IP");
            if (supplied == null || supplied.size() != 1 || supplied.get(0).length() > 45
                    || !(io.netty.util.NetUtil.isValidIpV4Address(supplied.get(0))
                    || io.netty.util.NetUtil.isValidIpV6Address(supplied.get(0)))) {
                return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
            }
            // Parse a validated literal only; never perform DNS based on a client header.
            try {
                address = java.net.InetAddress.getByAddress(
                        io.netty.util.NetUtil.createByteArrayFromIpAddressString(supplied.get(0)))
                        .getHostAddress();
            } catch (java.net.UnknownHostException invalid) {
                return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
            }
        }
        return Mono.just("source:" + address);
    }
}
