package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartItem;
import org.apache.ibatis.annotations.Param;

public interface CartCheckedMapper {
    CartItem selectOwnedForUpdate(@Param("memberId") long memberId, @Param("cartItemId") long cartItemId);

    int updateChecked(@Param("memberId") long memberId, @Param("authVersion") long authVersion,
                      @Param("cartItemId") long cartItemId, @Param("checked") int checked,
                      @Param("version") long version);
}
