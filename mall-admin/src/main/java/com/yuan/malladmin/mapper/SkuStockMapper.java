package com.yuan.malladmin.mapper;

import com.yuan.malladmin.dto.SkuUpdateCommand;
import com.yuan.malladmin.model.SkuStock;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SkuStockMapper {
    List<SkuStock> selectByProductId(@Param("productId") Long productId);

    int insert(SkuStock sku);
    int updateForEdit(
            @Param("productId") Long productId,
            @Param("sku") SkuUpdateCommand sku);

    BigDecimal selectMinEnabledPrice(@Param("productId") Long productId);

    int updateStatus(
            @Param("id") Long id,
            @Param("productId") Long productId,
            @Param("version") Long version,
            @Param("status") Integer status);
}
