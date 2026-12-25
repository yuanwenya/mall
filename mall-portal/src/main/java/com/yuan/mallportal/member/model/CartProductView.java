package com.yuan.mallportal.member.model;

import java.math.BigDecimal;
import java.util.List;

public record CartProductView(long id, String name,
                              List<Attribute> productAttributeList, List<Sku> skuStockList) {
    public CartProductView {
        productAttributeList = List.copyOf(productAttributeList);
        skuStockList = List.copyOf(skuStockList);
    }
    public record Attribute(long id, String name, int required, int inputType, List<String> options) {
        public Attribute { options = List.copyOf(options); }
    }
    public record Sku(long id, long productId, String skuCode, String specJson,
                      BigDecimal price, int stock, int lockStock, int availableStock) { }
    public record ProductRow(long id, String name, long categoryId) { }
    public record AttributeRow(long id, String name, int required, int inputType) { }
    public record OptionRow(long attributeId, String value) { }
}
