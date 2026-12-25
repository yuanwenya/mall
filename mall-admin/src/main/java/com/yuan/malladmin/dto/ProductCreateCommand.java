package com.yuan.malladmin.dto;

import java.util.List;
import java.util.ArrayList;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class ProductCreateCommand {
    @NotBlank(message = "商品名称不能为空")
    @Size(max = 200, message = "商品名称不能超过200个字符")
    private String name;

    @NotNull(message = "分类不能为空")
    @Positive(message = "分类id必须大于0")
    private Long categoryId;
    @Positive
    private Long brandId;
    public Long getBrandId(){return brandId;}
    public void setBrandId(Long id){brandId=id;}


    @Valid
    @NotEmpty(message = "至少提供一个SKU")
    @Size(max = 100, message = "单个商品最多100个SKU")
    private List<@NotNull SkuCreateCommand> skus;

    @Valid
    @NotNull(message = "商品参数列表不能为null")
    @Size(max = 100, message = "每个商品最多100个参数")
    private List<@NotNull ProductParameterCommand> parameters = new ArrayList<>();

    public List<ProductParameterCommand> getParameters() { return parameters; }
    public void setParameters(List<ProductParameterCommand> parameters) { this.parameters = parameters; }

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
    public List<SkuCreateCommand> getSkus() {
        return skus;
    }
    public void setSkus(List<SkuCreateCommand> skus) {
        this.skus = skus;
    }
}
