package com.yuan.malladmin.model;

import java.util.ArrayList;
import java.util.List;

public class ProductAttribute {
    private Long id;
    private Long categoryId;
    private String name;
    private Integer type;
    private Integer required;
    private Integer inputType;
    private Integer sort;
    private List<String> options = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }
    public Integer getRequired() { return required; }
    public void setRequired(Integer required) { this.required = required; }
    public Integer getInputType() { return inputType; }
    public void setInputType(Integer inputType) { this.inputType = inputType; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options; }
}
