package com.yuan.mallgateway;

import com.yuan.mallgateway.protection.RedisTokenBucket;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Flux;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RedisTokenBucketTest {
    @Test void scriptResultControlsAdmission() {
        var redis=mock(ReactiveStringRedisTemplate.class);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),anyList(),anyList())).thenReturn(Flux.just(1L),Flux.just(0L));
        var bucket=new RedisTokenBucket(redis,2,4);
        assertTrue(bucket.allow("r","admin:7").block());
        assertFalse(bucket.allow("r","admin:7").block());
        verify(redis,times(2)).execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                eq(List.of(RedisTokenBucket.key("r","admin:7"))),eq(List.of("2","4")));
    }
    @Test void redisErrorIsNeverConvertedIntoAllowed() {
        var redis=mock(ReactiveStringRedisTemplate.class);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),anyList(),anyList())).thenReturn(Flux.error(new IllegalStateException("unavailable")));
        assertThrows(IllegalStateException.class,()->new RedisTokenBucket(redis,2,4).allow("r","actor").block());
    }
    @Test void emptyRedisResultIsAnError() {
        var redis=mock(ReactiveStringRedisTemplate.class);
        when(redis.execute(org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),anyList(),anyList())).thenReturn(Flux.empty());
        assertThrows(java.util.NoSuchElementException.class,()->new RedisTokenBucket(redis,2,4).allow("r","actor").block());
    }
}
