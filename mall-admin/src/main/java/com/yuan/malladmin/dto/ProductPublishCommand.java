package com.yuan.malladmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class ProductPublishCommand {
    @NotNull(message = "上架状态不能为空")
    @Min(value = 0, message = "上架状态只能是0或1")
    @Max(value = 1, message = "上架状态只能是0或1")
    private Integer publishStatus;

    @NotNull(message = "商品版本不能为空")
    @Min(value = 0, message = "商品版本不能小于0")
    private Long version;

    public Integer getPublishStatus() {
        return publishStatus;
    }
    public void setPublishStatus(Integer publishStatus) {
        this.publishStatus = publishStatus;
    }
    public Long getVersion() {
        return version;
    }
    public void setVersion(Long version) {
        this.version = version;
    }
}