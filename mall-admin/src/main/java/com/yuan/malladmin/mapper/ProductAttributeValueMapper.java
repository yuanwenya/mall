package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.ProductAttributeValue;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductAttributeValueMapper {
    List<ProductAttributeValue> selectByProductId(@Param("productId") Long productId);
    int insert(ProductAttributeValue value);
    int deleteByProductId(@Param("productId") Long productId);
}
