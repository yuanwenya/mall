package com.yuan.malladmin.controller;

import com.yuan.malladmin.common.ApiResponse;
import com.yuan.malladmin.common.PageResult;
import com.yuan.malladmin.dto.*;
import com.yuan.malladmin.model.Product;
import com.yuan.malladmin.service.ProductService;
import com.yuan.malladmin.service.AdminPermissionService;
import com.yuan.malladmin.service.ProductCacheService;
import com.yuan.malladmin.service.ProductQueryPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/products")
public class ProductController {
    private final ProductService productService;
    private final AdminPermissionService permissionService;
    private final ProductCacheService productCacheService;
    private final boolean detailCacheEnabled;
    private final ProductQueryPolicy productQueryPolicy;

    public ProductController(ProductService productService, AdminPermissionService permissionService,
            ProductCacheService productCacheService,
            ProductQueryPolicy productQueryPolicy,
            @Value("${mall.cache.product-detail.enabled:false}") boolean detailCacheEnabled,
            @Value("${mall.cache.invalidation.enabled:false}") boolean invalidationEnabled) {
        if (detailCacheEnabled && !invalidationEnabled) {
            throw new IllegalStateException("开启商品详情缓存时必须同时开启缓存失效扫描");
        }
        this.productService = productService;
        this.permissionService = permissionService;
        this.productCacheService = productCacheService;
        this.detailCacheEnabled = detailCacheEnabled;
        this.productQueryPolicy = productQueryPolicy;
    }
    @GetMapping("/{id}")
    public ApiResponse<ProductDetail> detail(
            @PathVariable("id") @Min(value = 1, message = "商品id必须大于0") Long id) {
        permissionService.require("product:read");
        ProductDetail detail = detailCacheEnabled
                ? productCacheService.getDetail(id)
                : productService.detail(id);
        return new ApiResponse<>(200, "操作成功", detail);
    }

    @GetMapping
    public ApiResponse<PageResult<Product>> list(
            @Valid @ModelAttribute ProductQueryParam query) {
        permissionService.require("product:read");
        productQueryPolicy.validatePageSize(query.getPageSize());
        return new ApiResponse<>(200, "操作成功", productService.list(query));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Long> create(@Valid @RequestBody ProductCreateCommand command) {
        permissionService.require("product:write");
        return new ApiResponse<>(200, "创建成功", productService.create(command));
    }
    @PatchMapping("/{id}/publish-status")
    public ApiResponse<Void> changePublishStatus(
            @PathVariable("id") @Min(value = 1, message = "商品id必须大于0") Long id,
            @Valid @RequestBody ProductPublishCommand command) {
        permissionService.require("product:write");
        productService.changePublishStatus(id, command);
        return new ApiResponse<>(200, "状态更新成功", null);
    }
    @DeleteMapping("/{id}")
    public ApiResponse<Void> logicalDelete(
            @PathVariable("id") @Min(value = 1, message = "商品id必须大于0") Long id,
            @RequestParam("version") @Min(value = 0, message = "商品版本不能小于0") Long version) {
        permissionService.require("product:write");
        productService.logicalDelete(id, version);
        return new ApiResponse<>(200, "删除成功", null);
    }
    @PostMapping("/{productId}/skus")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Long> addSku(
            @PathVariable("productId") @Min(value = 1, message = "商品id必须大于0") Long productId,
            @Valid @RequestBody SkuAddCommand command) {
        permissionService.require("product:write");
        return new ApiResponse<>(200, "SKU创建成功", productService.addSku(productId, command));
    }

    @PatchMapping("/{productId}/skus/{skuId}/status")
    public ApiResponse<Void> changeSkuStatus(
            @PathVariable("productId") @Min(value = 1, message = "商品id必须大于0") Long productId,
            @PathVariable("skuId") @Min(value = 1, message = "SKU id必须大于0") Long skuId,
            @Valid @RequestBody SkuStatusCommand command) {
        permissionService.require("product:write");
        productService.changeSkuStatus(productId, skuId, command);
        return new ApiResponse<>(200, "SKU状态更新成功", null);
    }

    @PatchMapping("/{id}")
    public ApiResponse<Void> update(
            @PathVariable("id") @Min(value = 1, message = "商品id必须大于0") Long id,
            @Valid @RequestBody ProductUpdateCommand command) {
        permissionService.require("product:write");
        productService.update(id, command);
        return new ApiResponse<>(200, "更新成功", null);
    }
}
