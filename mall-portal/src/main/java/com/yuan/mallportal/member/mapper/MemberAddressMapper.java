package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.MemberReceiveAddress;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface MemberAddressMapper {
    List<MemberReceiveAddress> selectByMemberId(@Param("memberId") long memberId);

    MemberReceiveAddress selectOwned(@Param("memberId") long memberId, @Param("id") long id);
}
