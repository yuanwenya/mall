package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.MemberReceiveAddress;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import org.apache.ibatis.annotations.Param;

public interface MemberAddressChangeMapper {
    Long lockActiveMember(@Param("memberId") long memberId, @Param("authVersion") long authVersion);
    MemberReceiveAddress selectOwnedForUpdate(@Param("memberId") long memberId, @Param("id") long id);
    int clearOtherDefaults(@Param("memberId") long memberId, @Param("id") long id);
    int updateOwned(@Param("memberId") long memberId, @Param("id") long id,
                    @Param("command") MemberAddressAddCommand command);
    int deleteOwned(@Param("memberId") long memberId, @Param("id") long id);
}
