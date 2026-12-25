package com.yuan.malladmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SkuStatusCommand {
    @NotNull(message = "商品版本不能为空")
    @Min(value = 0, message = "商品版本不能小于0")
    private Long productVersion;

    @NotNull(message = "SKU版本不能为空")
    @Min(value = 0, message = "SKU版本不能小于0")
    private Long skuVersion;

    @NotNull(message = "SKU状态不能为空")
    @Min(value = 0, message = "SKU状态只能是0或1")
    @Max(value = 1, message = "SKU状态只能是0或1")
    private Integer status;

    public Long getProductVersion() {
        return productVersion;
    }

    public void setProductVersion(Long productVersion) {
        this.productVersion = productVersion;
    }

    public Long getSkuVersion() {
        return skuVersion;
    }

    public void setSkuVersion(Long skuVersion) {
        this.skuVersion = skuVersion;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
