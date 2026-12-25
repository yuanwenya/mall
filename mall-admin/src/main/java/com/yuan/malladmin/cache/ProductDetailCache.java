package com.yuan.malladmin.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.dto.ProductDetail;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class ProductDetailCache {
    private static final Logger log = LoggerFactory.getLogger(ProductDetailCache.class);
    private static final String NOT_FOUND_MARKER = "__PRODUCT_NOT_FOUND_V1__";
    private static final DefaultRedisScript<List> READ = script("product-detail-read.lua", List.class);
    private static final DefaultRedisScript<Long> FILL = script("product-detail-fill.lua", Long.class);
    private static final DefaultRedisScript<Long> INVALIDATE = script("product-detail-invalidate.lua", Long.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final CacheKeys keys;

    public enum Status { MISS, HIT, NOT_FOUND }
    public record Lookup(Status status, ProductDetail detail, String fenceVersion) { }

    public ProductDetailCache(StringRedisTemplate redis, ObjectMapper objectMapper, CacheKeys keys) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.keys = keys;
    }

    public Lookup get(Long productId) {
        List<?> snapshot = redis.execute(READ, keyPair(productId));
        if (snapshot == null || snapshot.size() != 2
                || !(snapshot.get(0) instanceof String json)
                || !(snapshot.get(1) instanceof String fence)) {
            throw new DataAccessResourceFailureException("商品缓存脚本返回格式无效");
        }
        if (!validFence(fence)) {
            throw new DataAccessResourceFailureException("商品缓存版本格式无效");
        }
        if (json.isEmpty()) {
            return new Lookup(Status.MISS, null, fence);
        }
        if (NOT_FOUND_MARKER.equals(json)) {
            return new Lookup(Status.NOT_FOUND, null, fence);
        }
        try {
            ProductDetail detail = objectMapper.readValue(json, ProductDetail.class);
            if (detail == null || detail.getProduct() == null
                    || !productId.equals(detail.getProduct().getId())
                    || detail.getSkuList() == null || detail.getParameters() == null
                    || detail.getProduct().getVersion() == null || detail.getProduct().getVersion() < 0
                    || (!fence.isEmpty() && versionText(detail.getProduct().getVersion()).compareTo(fence) < 0)) {
                return invalidValue(productId, fence);
            }
            return new Lookup(Status.HIT, detail, fence);
        } catch (JsonProcessingException ex) {
            return invalidValue(productId, fence);
        }
    }

    public boolean put(Long productId, ProductDetail detail) throws JsonProcessingException {
        List<String> productKeys = keyPair(productId);
        if (detail == null || detail.getProduct() == null
                || !productId.equals(detail.getProduct().getId())
                || detail.getSkuList() == null || detail.getParameters() == null
                || detail.getProduct().getVersion() == null || detail.getProduct().getVersion() < 0) {
            throw new IllegalArgumentException("商品缓存内容必须完整且与商品id一致");
        }
        String json = objectMapper.writeValueAsString(detail);
        // 教学参数：120秒基础有效期＋0至30秒随机抖动。
        String ttl = Integer.toString(120 + ThreadLocalRandom.current().nextInt(31));
        return applied(redis.execute(FILL, productKeys, "DETAIL", json,
                versionText(detail.getProduct().getVersion()), ttl));
    }

    public boolean putNotFound(Long productId, String observedFence) {
        if (observedFence == null || !validFence(observedFence)) {
            throw new IllegalArgumentException("不存在标记必须携带查询前的版本栅栏快照");
        }
        return applied(redis.execute(FILL, keyPair(productId), "NOT_FOUND", NOT_FOUND_MARKER,
                observedFence, "30"));
    }

    public void invalidate(Long productId, long version) {
        if (!applied(redis.execute(INVALIDATE, keyPair(productId), versionText(version)))) {
            throw new DataAccessResourceFailureException("商品缓存失效脚本未完成");
        }
    }

    private Lookup invalidValue(Long productId, String fence) {
        // 不直接DEL，避免删除并发请求刚修复的值；回源成功后条件覆盖，否则等待原TTL。
        log.warn("商品详情缓存内容无效，商品id={}", productId);
        return new Lookup(Status.MISS, null, fence);
    }

    private List<String> keyPair(Long productId) {
        return List.of(keys.productDetail(productId), keys.productFence(productId));
    }

    private static String versionText(long version) {
        if (version < 0) throw new IllegalArgumentException("商品版本不能小于0");
        return String.format(Locale.ROOT, "%019d", version);
    }

    private static boolean validFence(String value) {
        return value.isEmpty() || (value.matches("[0-9]{19}") && value.compareTo("9223372036854775807") <= 0);
    }

    private static boolean applied(Long result) {
        if (result == null || (result != 0 && result != 1)) {
            throw new DataAccessResourceFailureException("商品缓存脚本返回状态无效");
        }
        return result == 1;
    }

    private static <T> DefaultRedisScript<T> script(String filename, Class<T> resultType) {
        DefaultRedisScript<T> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("redis/" + filename));
        script.setResultType(resultType);
        return script;
    }
}
