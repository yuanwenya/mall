package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.ProductAttribute;
import com.yuan.malladmin.model.ProductAttributeOption;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductAttributeMapper {
    List<ProductAttribute> selectByCategoryId(@Param("categoryId") Long categoryId);
    List<ProductAttributeOption> selectOptionsByCategoryId(@Param("categoryId") Long categoryId);
}
