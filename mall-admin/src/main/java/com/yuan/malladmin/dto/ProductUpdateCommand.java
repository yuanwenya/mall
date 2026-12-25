package com.yuan.malladmin.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class ProductUpdateCommand {
    @NotBlank(message = "商品名称不能为空")
    @Size(max = 200, message = "商品名称不能超过200个字符")
    private String name;

    @NotNull(message = "分类不能为空")
    @Positive(message = "分类id必须大于0")
    private Long categoryId;
    @Positive
    private Long brandId;
    public Long getBrandId(){return brandId;}
    @JsonIgnore private boolean brandProvided;
    @JsonIgnore public boolean isBrandProvided(){return brandProvided;}
    public void setBrandId(Long id){brandId=id;brandProvided=true;}


    @NotNull(message = "商品版本不能为空")
    @Min(value = 0, message = "商品版本不能小于0")
    private Long version;

    @Valid
    @NotNull(message = "SKU修改列表不能为null")
    @Size(max = 100, message = "每次最多修改100个SKU")
    private List<@NotNull SkuUpdateCommand> skuUpdates = new ArrayList<>();

    @Valid
    @Size(max = 100, message = "每个商品最多100个参数")
    private List<@NotNull ProductParameterCommand> parameters;

    private boolean parametersProvided;

    public List<ProductParameterCommand> getParameters() { return parameters; }
    public void setParameters(List<ProductParameterCommand> parameters) {
        this.parameters = parameters;
        this.parametersProvided = true;
    }

    @JsonIgnore
    public boolean isParametersProvided() { return parametersProvided; }

    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public Long getCategoryId() {
        return categoryId;
    }
    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }
    public Long getVersion() {
        return version;
    }
    public void setVersion(Long version) {
        this.version = version;
    }
    public List<SkuUpdateCommand> getSkuUpdates() {
        return skuUpdates;
    }
    public void setSkuUpdates(List<SkuUpdateCommand> skuUpdates) {
        this.skuUpdates = skuUpdates;
    }
}
