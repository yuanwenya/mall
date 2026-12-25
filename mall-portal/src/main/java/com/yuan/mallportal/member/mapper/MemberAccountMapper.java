package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.MemberAccount;
import com.yuan.mallportal.member.model.MemberCredentials;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberAccountMapper {
    int insertAccount(@Param("username") String username, @Param("passwordHash") String passwordHash);
    MemberCredentials selectCredentialsByUsername(@Param("username") String username);
    MemberAccount selectAccountById(@Param("id") long id);
    int changePasswordAndAdvanceVersion(@Param("id") long id, @Param("passwordHash") String passwordHash,
                                         @Param("expectedVersion") long expectedVersion);
}
