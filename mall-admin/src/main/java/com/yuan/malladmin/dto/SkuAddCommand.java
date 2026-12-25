package com.yuan.malladmin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SkuAddCommand {
    @NotNull(message = "商品版本不能为空")
    @Min(value = 0, message = "商品版本不能小于0")
    private Long productVersion;

    @Valid
    @NotNull(message = "SKU内容不能为空")
    private SkuCreateCommand sku;

    public Long getProductVersion() {
        return productVersion;
    }

    public void setProductVersion(Long productVersion) {
        this.productVersion = productVersion;
    }

    public SkuCreateCommand getSku() {
        return sku;
    }

    public void setSku(SkuCreateCommand sku) {
        this.sku = sku;
    }
}
