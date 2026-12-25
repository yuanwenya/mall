package com.yuan.mallportal.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberCartWriteMapper {
    int updateQuantity(@Param("cartItemId") long cartItemId, @Param("memberId") long memberId,
            @Param("authVersion") long authVersion, @Param("quantity") int quantity,
            @Param("expectedVersion") long expectedVersion);
}
