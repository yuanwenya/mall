package com.yuan.malladmin.service;

import com.yuan.malladmin.dto.ProductParameterCommand;
import com.yuan.malladmin.exception.InvalidRequestException;
import com.yuan.malladmin.mapper.ProductAttributeValueMapper;
import com.yuan.malladmin.model.ProductAttribute;
import com.yuan.malladmin.model.ProductAttributeValue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductParameterService {
    private final ProductAttributeService attributeService;
    private final ProductAttributeValueMapper valueMapper;

    public ProductParameterService(ProductAttributeService attributeService,
            ProductAttributeValueMapper valueMapper) {
        this.attributeService = attributeService;
        this.valueMapper = valueMapper;
    }

    public List<ProductAttributeValue> listByProductId(Long productId) {
        return valueMapper.selectByProductId(productId);
    }

    public List<ProductAttributeValue> prepareValues(
            Long categoryId, List<ProductParameterCommand> input) {
        if (input == null || input.size() > 100) {
            throw new InvalidRequestException("商品参数列表不能为null，且最多100项");
        }
        List<ProductAttribute> definitions = attributeService.listByCategoryId(categoryId).stream()
                .filter(attribute -> Integer.valueOf(1).equals(attribute.getType()))
                .toList();
        Map<Long, ProductAttribute> byId = new HashMap<>();
        for (ProductAttribute attribute : definitions) {
            byId.put(attribute.getId(), attribute);
        }
        Map<Long, String> normalized = new HashMap<>();
        List<ProductAttributeValue> values = new ArrayList<>();
        for (ProductParameterCommand item : input) {
            if (item == null || item.getAttributeId() == null || item.getAttributeId() <= 0
                    || item.getValue() == null || item.getValue().length() > 64) {
                throw new InvalidRequestException("商品参数属性id或值格式不正确");
            }
            ProductAttribute attribute = byId.get(item.getAttributeId());
            if (attribute == null) {
                throw new InvalidRequestException("参数不属于当前分类或不是商品参数");
            }
            String text = item.getValue().trim();
            if (text.isBlank()) {
                throw new InvalidRequestException("商品参数值不能为空");
            }
            if (normalized.putIfAbsent(item.getAttributeId(), text) != null) {
                throw new InvalidRequestException("请求内商品参数属性id重复");
            }
            if (Integer.valueOf(1).equals(attribute.getInputType())
                    && !attribute.getOptions().contains(text)) {
                throw new InvalidRequestException("参数" + attribute.getName() + "的值不在允许选项中");
            }
            ProductAttributeValue value = new ProductAttributeValue();
            value.setAttributeId(attribute.getId());
            value.setName(attribute.getName());
            value.setValue(text);
            values.add(value);
        }
        for (ProductAttribute attribute : definitions) {
            if (Integer.valueOf(1).equals(attribute.getRequired())
                    && !normalized.containsKey(attribute.getId())) {
                throw new InvalidRequestException("缺少必填商品参数：" + attribute.getName());
            }
        }
        return values;
    }

    // 仅加入调用方的商品事务，防止绕过父商品锁/版本协议独立替换参数。
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void replaceValues(Long productId, List<ProductAttributeValue> values) {
        valueMapper.deleteByProductId(productId);
        for (ProductAttributeValue value : values) {
            value.setProductId(productId);
            if (valueMapper.insert(value) != 1 || value.getId() == null) {
                throw new IllegalStateException("商品参数插入结果异常");
            }
        }
    }
}
