package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** All four operations must be composed inside one writable add-to-cart transaction. */
@Mapper
public interface MemberCartAddMapper {
    Long lockActiveMember(@Param("memberId") long memberId,
                          @Param("authVersion") long authVersion);

    CartItem selectItemForUpdate(@Param("memberId") long memberId,
                                 @Param("skuId") long skuId);

    int incrementQuantity(@Param("memberId") long memberId,
                          @Param("authVersion") long authVersion,
                          @Param("skuId") long skuId,
                          @Param("quantity") int quantity);

    int insertItem(@Param("memberId") long memberId,
                   @Param("authVersion") long authVersion,
                   @Param("skuId") long skuId,
                   @Param("quantity") int quantity);
}
