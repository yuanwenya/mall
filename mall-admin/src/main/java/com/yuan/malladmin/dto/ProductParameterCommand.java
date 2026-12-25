package com.yuan.malladmin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class ProductParameterCommand {
    @NotNull(message = "参数属性id不能为空")
    @Positive(message = "参数属性id必须大于0")
    private Long attributeId;

    @NotBlank(message = "商品参数值不能为空")
    @Size(max = 64, message = "商品参数值不能超过64个字符")
    private String value;

    public Long getAttributeId() { return attributeId; }
    public void setAttributeId(Long attributeId) { this.attributeId = attributeId; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}
