package com.yuan.malladmin.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.yuan.malladmin.model.Product;
import com.yuan.malladmin.model.ProductAttributeValue;
import com.yuan.malladmin.model.SkuStock;
import java.util.List;

public class ProductDetail {
    private final Product product;
    private final List<SkuStock> skuList;
    private final List<ProductAttributeValue> parameters;

    @JsonCreator
    public ProductDetail(@JsonProperty("product") Product product,
            @JsonProperty("skuList") List<SkuStock> skuList,
            @JsonProperty("parameters") List<ProductAttributeValue> parameters) {
        this.product = product;
        this.skuList = skuList;
        this.parameters = parameters;
    }

    public Product getProduct() {
        return product;
    }

    public List<SkuStock> getSkuList() {
        return skuList;
    }

    public List<ProductAttributeValue> getParameters() { return parameters; }
}
