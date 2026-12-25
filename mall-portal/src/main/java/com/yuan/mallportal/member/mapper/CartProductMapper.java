package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartProductView.*;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CartProductMapper {
    ProductRow selectSellableProduct(@Param("productId") long productId);
    List<AttributeRow> selectSalesAttributes(@Param("categoryId") long categoryId);
    List<OptionRow> selectSalesOptions(@Param("categoryId") long categoryId);
    List<Sku> selectEnabledSkus(@Param("productId") long productId);
}
