package com.yuan.mallgateway.protection;

import io.netty.channel.ChannelOption;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration(proxyBeanMethods = false)
public class GatewayProtectionConfig {
    @Bean public ClientSourceKeyResolver clientSourceKeyResolver(
            @Value("${mall.protection.trusted-proxy-ip:}") String proxy) {
        return new ClientSourceKeyResolver(proxy);
    }
    @Bean public WebClient rateIdentityClient(@Value("${mall.protection.auth-url}") String base) {
        URI uri = URI.create(base);
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath()))) {
            throw new IllegalArgumentException("Invalid auth identity base URL");
        }
        var http = HttpClient.create().option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 500)
                .responseTimeout(Duration.ofSeconds(1)).followRedirect(false);
        return WebClient.builder().baseUrl(base).clientConnector(new ReactorClientHttpConnector(http))
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(8192)).build();
    }
    @Bean public RedisTokenBucket r14TokenBucket(ReactiveStringRedisTemplate redis,
            @Value("${mall.protection.rate:2}") int rate, @Value("${mall.protection.burst:4}") int burst) {
        return new RedisTokenBucket(redis, rate, burst);
    }
}
