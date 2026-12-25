package com.yuan.malladmin.dto;

import java.math.BigDecimal;
import java.util.Map;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SkuCreateCommand {
    @NotBlank(message = "SKU编码不能为空")
    @Size(max = 64, message = "SKU编码不能超过64个字符")
    private String skuCode;

    @NotEmpty(message = "SKU规格不能为空")
    @Size(max = 20, message = "每个SKU最多20个规格项")
    private Map<
            @NotBlank @Size(max = 32) String,
            @NotBlank @Size(max = 64) String> specs;

    @NotNull(message = "SKU价格不能为空")
    @DecimalMin(value = "0.00", message = "SKU价格不能小于0")
    @Digits(integer = 16, fraction = 2, message = "SKU价格最多16位整数和2位小数")
    private BigDecimal price;

    @NotNull(message = "SKU库存不能为空")
    @Min(value = 0, message = "SKU库存不能小于0")
    @Max(value = 1000000, message = "单SKU初始库存不能超过1000000")
    private Integer stock;

    public String getSkuCode() {
        return skuCode;
    }
    public void setSkuCode(String skuCode) {
        this.skuCode = skuCode;
    }
    public Map<String, String> getSpecs() {
        return specs;
    }
    public void setSpecs(Map<String, String> specs) {
        this.specs = specs;
    }
    public BigDecimal getPrice() {
        return price;
    }
    public void setPrice(BigDecimal price) {
        this.price = price;
    }
    public Integer getStock() {
        return stock;
    }
    public void setStock(Integer stock) {
        this.stock = stock;
    }
}