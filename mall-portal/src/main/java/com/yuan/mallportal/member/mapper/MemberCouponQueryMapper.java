package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.MemberCouponListItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberCouponQueryMapper {
    long countOwned(@Param("memberId") long memberId);
    List<MemberCouponListItem> selectOwnedPage(@Param("memberId") long memberId,
            @Param("offset") long offset, @Param("limit") int limit);
}
