package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import org.apache.ibatis.annotations.Param;

public interface MemberAddressWriteMapper {
    int insertOwned(@Param("memberId") long memberId, @Param("authVersion") long authVersion,
                    @Param("command") MemberAddressAddCommand command);
}
