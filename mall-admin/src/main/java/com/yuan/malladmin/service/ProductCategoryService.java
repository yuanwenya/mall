package com.yuan.malladmin.service;

import com.yuan.malladmin.mapper.ProductCategoryMapper;
import com.yuan.malladmin.model.ProductCategory;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductCategoryService {
    private final ProductCategoryMapper categoryMapper;

    public ProductCategoryService(ProductCategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    public List<ProductCategory> listByParentId(Long parentId) {
        return categoryMapper.selectByParentId(parentId);
    }
}