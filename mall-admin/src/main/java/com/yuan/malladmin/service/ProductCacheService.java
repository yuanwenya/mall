package com.yuan.malladmin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.yuan.malladmin.cache.ProductDetailCache;
import com.yuan.malladmin.dto.ProductDetail;
import com.yuan.malladmin.exception.InvalidRequestException;
import com.yuan.malladmin.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class ProductCacheService {
    private static final Logger log = LoggerFactory.getLogger(ProductCacheService.class);
    private final ProductDetailCache cache;
    private final ProductService productService;
    private final ProductLoadCoordinator loads;
    private final ProductRebuildCoordinator rebuilds;

    public ProductCacheService(ProductDetailCache cache, ProductService productService,
            ProductLoadCoordinator loads, ProductRebuildCoordinator rebuilds) {
        this.cache = cache;
        this.productService = productService;
        this.loads = loads;
        this.rebuilds = rebuilds;
    }

    public ProductDetail getDetail(Long productId) {
        if (productId == null || productId <= 0) {
            throw new InvalidRequestException("商品id必须大于0");
        }
        ProductDetailCache.Lookup first = lookup(productId);
        ProductDetail cached = cachedDetail(productId, first);
        if (cached != null) return cached;
        return loads.load(productId, () -> loadAfterRecheck(productId, first != null));
    }

    private ProductDetailCache.Lookup lookup(Long productId) {
        try {
            return cache.get(productId);
        } catch (DataAccessException ex) {
            logCacheFailure("读取", productId, ex);
            return null;
        }
    }

    private ProductDetail cachedDetail(Long productId, ProductDetailCache.Lookup result) {
        if (result == null) return null;
        if (result.status() == ProductDetailCache.Status.HIT) {
            log.debug("商品详情缓存命中，商品id={}", productId);
            return result.detail();
        }
        if (result.status() == ProductDetailCache.Status.NOT_FOUND) {
            log.debug("商品详情命中不存在标记，商品id={}", productId);
            throw new ResourceNotFoundException("商品不存在");
        }
        return null;
    }

    private ProductDetail loadAfterRecheck(Long productId, boolean cacheAvailable) {
        ProductDetailCache.Lookup second = cacheAvailable ? lookup(productId) : null;
        return rebuilds.load(productId, second, snapshot -> loadFromSnapshot(productId, snapshot));
    }

    private ProductDetail loadFromSnapshot(Long productId, ProductDetailCache.Lookup snapshot) {
        ProductDetail cached = cachedDetail(productId, snapshot);
        if (cached != null) return cached;
        boolean cacheAvailable = snapshot != null;
        String observedFence = cacheAvailable ? snapshot.fenceVersion() : null;
        ProductDetail detail;
        try {
            log.debug("商品详情开始回源，商品id={}", productId);
            detail = productService.detail(productId);
        } catch (ResourceNotFoundException ex) {
            if (cacheAvailable) {
                try {
                    if (!cache.putNotFound(productId, observedFence)) {
                        log.debug("商品不存在标记回填被版本栅栏拒绝，商品id={}", productId);
                    }
                } catch (DataAccessException cacheEx) {
                    logCacheFailure("写不存在标记", productId, cacheEx);
                }
            }
            throw ex;
        }
        if (cacheAvailable) {
            try {
                if (!cache.put(productId, detail)) {
                    log.debug("商品详情旧版本回填被拒绝，商品id={}", productId);
                }
            } catch (DataAccessException | JsonProcessingException ex) {
                logCacheFailure("写详情", productId, ex);
            }
        }
        return detail;
    }

    private void logCacheFailure(String operation, Long productId, Exception ex) {
        log.warn("商品缓存{}失败，商品id={}，异常类型={}", operation, productId, ex.getClass().getSimpleName());
    }
}
