package com.yuan.mallportal.mapper;

import com.yuan.mallportal.pricing.SkuPromotion;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CheckoutPromotionMapper {
    List<SkuPromotion> selectActiveBySkuIds(@Param("skuIds") List<Long> skuIds);
}
