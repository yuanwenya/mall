package com.yuan.mallgateway.protection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import reactor.core.publisher.Mono;

/** Atomic Redis-time bucket. Redis errors propagate; they never imply permission to proceed. */
public final class RedisTokenBucket {
    private final ReactiveStringRedisTemplate redis;
    private final DefaultRedisScript<Long> script;
    private final int rate, burst;
    public RedisTokenBucket(ReactiveStringRedisTemplate redis, int rate, int burst) {
        if (rate < 1 || rate > 100 || burst < rate || burst > 200) throw new IllegalArgumentException("Invalid bucket bounds");
        this.redis = redis; this.rate = rate; this.burst = burst;
        script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("r14-token-bucket.lua"));
        script.setResultType(Long.class);
    }
    public Mono<Boolean> allow(String route, String identity) {
        return redis.execute(script, List.of(key(route, identity)),
                List.of(Integer.toString(rate), Integer.toString(burst)))
                .single().map(value -> value == 1L);
    }
    public static String key(String route, String identity) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((route + "\n" + identity).getBytes(StandardCharsets.UTF_8));
            return "mall:rebuild:r14:rate:" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
