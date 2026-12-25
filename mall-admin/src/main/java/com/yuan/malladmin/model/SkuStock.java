package com.yuan.malladmin.model;

import java.math.BigDecimal;

public class SkuStock {
    private Long id;
    private Long productId;
    private String skuCode;
    private String specJson;
    private BigDecimal price;
    private Integer stock;
    private Integer lockStock;
    private Integer status;
    private Long version;

    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;
    }
    public Long getProductId() {
        return productId;
    }
    public void setProductId(Long productId) {
        this.productId = productId;
    }
    public String getSkuCode() {
        return skuCode;
    }
    public void setSkuCode(String skuCode) {
        this.skuCode = skuCode;
    }
    public String getSpecJson() {
        return specJson;
    }
    public void setSpecJson(String specJson) {
        this.specJson = specJson;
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
    public Integer getLockStock() {
        return lockStock;
    }
    public void setLockStock(Integer lockStock) {
        this.lockStock = lockStock;
    }
    public Integer getStatus() {
        return status;
    }
    public void setStatus(Integer status) {
        this.status = status;
    }
    public Long getVersion() {
        return version;
    }
    public void setVersion(Long version) {
        this.version = version;
    }
}