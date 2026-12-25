package com.yuan.mallportal.mapper;

import com.yuan.mallportal.pricing.SkuQuote;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CheckoutSkuMapper {
    List<SkuQuote> selectSellableByIds(@Param("skuIds") List<Long> skuIds);
}
