package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.ProductCategory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductCategoryMapper {
    List<ProductCategory> selectByParentId(@Param("parentId") Long parentId);

    ProductCategory selectById(@Param("id") Long id);
}