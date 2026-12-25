package com.yuan.mallportal.member.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberCartRemoveMapper {
    int softDeleteByIds(@Param("memberId") long memberId, @Param("ids") List<Long> ids);
    int softDeleteAll(@Param("memberId") long memberId);
}
