package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberCartListMapper {
    List<CartItem> selectByMemberId(@Param("memberId") long memberId);
}
