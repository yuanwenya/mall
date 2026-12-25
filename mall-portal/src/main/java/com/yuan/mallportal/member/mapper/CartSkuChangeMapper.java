package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CartSkuChangeMapper {
    CartItem selectOwnedItemForUpdate(@Param("memberId") long memberId, @Param("cartItemId") long cartItemId);
    Long selectTargetProduct(@Param("sourceSkuId") long sourceSkuId, @Param("targetSkuId") long targetSkuId);
    int deleteSource(@Param("memberId") long memberId, @Param("cartItemId") long cartItemId,
                     @Param("version") long version);
    int insertTarget(@Param("memberId") long memberId, @Param("authVersion") long authVersion,
                     @Param("sourceSkuId") long sourceSkuId, @Param("targetSkuId") long targetSkuId,
                     @Param("quantity") int quantity, @Param("checked") int checked);
}
