package com.yuan.malladmin.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class SkuUpdateCommand {
    @NotNull(message = "SKU id不能为空")
    @Positive(message = "SKU id必须大于0")
    private Long id;

    @NotNull(message = "SKU版本不能为空")
    @Min(value = 0, message = "SKU版本不能小于0")
    private Long version;

    @NotNull(message = "SKU价格不能为空")
    @DecimalMin(value = "0.00", message = "SKU价格不能小于0")
    @Digits(integer = 16, fraction = 2, message = "SKU价格最多16位整数和2位小数")
    private BigDecimal price;

    @NotNull(message = "SKU库存不能为空")
    @Min(value = 0, message = "SKU库存不能小于0")
    @Max(value = 1000000, message = "SKU库存不能超过1000000")
    private Integer stock;

    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;
    }
    public Long getVersion() {
        return version;
    }
    public void setVersion(Long version) {
        this.version = version;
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