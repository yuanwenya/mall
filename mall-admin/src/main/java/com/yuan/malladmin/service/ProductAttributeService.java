package com.yuan.malladmin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.exception.InvalidRequestException;
import com.yuan.malladmin.exception.ResourceNotFoundException;
import com.yuan.malladmin.mapper.ProductAttributeMapper;
import com.yuan.malladmin.mapper.ProductCategoryMapper;
import com.yuan.malladmin.model.ProductAttribute;
import com.yuan.malladmin.model.ProductAttributeOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

@Service
public class ProductAttributeService {
    private final ProductAttributeMapper attributeMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ObjectMapper objectMapper;

    public ProductAttributeService(ProductAttributeMapper attributeMapper,
            ProductCategoryMapper categoryMapper, ObjectMapper objectMapper) {
        this.attributeMapper = attributeMapper;
        this.categoryMapper = categoryMapper;
        this.objectMapper = objectMapper;
    }

    public List<ProductAttribute> listByCategoryId(Long categoryId) {
        if (categoryMapper.selectById(categoryId) == null) {
            throw new ResourceNotFoundException("分类不存在");
        }
        List<ProductAttribute> attributes = attributeMapper.selectByCategoryId(categoryId);
        Map<Long, ProductAttribute> byId = new HashMap<>();
        for (ProductAttribute attribute : attributes) {
            byId.put(attribute.getId(), attribute);
        }
        for (ProductAttributeOption option : attributeMapper.selectOptionsByCategoryId(categoryId)) {
            ProductAttribute attribute = byId.get(option.getAttributeId());
            if (attribute != null) {
                attribute.getOptions().add(option.getValue());
            }
        }
        return attributes;
    }

    public List<ProductAttribute> salesAttributes(Long categoryId) {
        return listByCategoryId(categoryId).stream()
                .filter(attribute -> Integer.valueOf(0).equals(attribute.getType()))
                .toList();
    }

    public Map<String, String> validateSpecs(
            List<ProductAttribute> definitions, Map<String, String> input) {
        if (definitions.isEmpty()) {
            throw new InvalidRequestException("分类尚未配置销售规格");
        }
        if (input == null || input.isEmpty() || input.size() > 20) {
            throw new InvalidRequestException("SKU规格必须包含1至20个规格项");
        }
        Map<String, String> normalized = new TreeMap<>();
        for (Map.Entry<String, String> entry : input.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new InvalidRequestException("SKU规格名称和值不能为空");
            }
            String name = entry.getKey().trim();
            String value = entry.getValue().trim();
            if (name.isBlank() || value.isBlank() || name.length() > 32 || value.length() > 64) {
                throw new InvalidRequestException("SKU规格名称或值格式不正确");
            }
            if (normalized.putIfAbsent(name, value) != null) {
                throw new InvalidRequestException("SKU规格名称规范化后重复");
            }
        }
        Map<String, ProductAttribute> byName = new HashMap<>();
        for (ProductAttribute attribute : definitions) {
            byName.put(attribute.getName(), attribute);
            if (Integer.valueOf(1).equals(attribute.getRequired())
                    && !normalized.containsKey(attribute.getName())) {
                throw new InvalidRequestException("缺少必填规格：" + attribute.getName());
            }
        }
        for (Map.Entry<String, String> entry : normalized.entrySet()) {
            ProductAttribute attribute = byName.get(entry.getKey());
            if (attribute == null) {
                throw new InvalidRequestException("当前分类不支持规格：" + entry.getKey());
            }
            if (Integer.valueOf(1).equals(attribute.getInputType())
                    && !attribute.getOptions().contains(entry.getValue())) {
                throw new InvalidRequestException("规格" + entry.getKey() + "的值不在允许选项中");
            }
        }
        return normalized;
    }

    public void validateStoredSpecs(List<ProductAttribute> definitions, String specJson) {
        Map<String, String> specs = new HashMap<>();
        try {
            JsonNode root = objectMapper.readTree(specJson);
            if (root == null || !root.isObject()) {
                throw new IllegalStateException("已存SKU规格不是JSON对象");
            }
            var fields = root.fieldNames();
            while (fields.hasNext()) {
                String name = fields.next();
                JsonNode value = root.get(name);
                if (!value.isTextual()) {
                    throw new IllegalStateException("已存SKU规格值不是字符串");
                }
                specs.put(name, value.textValue());
            }
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("已存SKU规格解析失败", ex);
        }
        validateSpecs(definitions, specs);
    }
}
