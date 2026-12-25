package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberAddressWriteMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import org.springframework.stereotype.Service;

@Service
public class MemberAddressAddService {
    private final MemberAccountService accounts;
    private final MemberAddressWriteMapper mapper;

    public MemberAddressAddService(MemberAccountService accounts, MemberAddressWriteMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public int add(MemberIdentity identity, MemberAddressAddCommand command) {
        if (command == null) throw new IllegalArgumentException("地址不能为空");
        var member = accounts.requireActiveAccount(identity);
        int count = mapper.insertOwned(member.id(), member.authVersion(), command);
        if (count == 0) throw new MemberAccessRejectedException();
        if (count != 1) throw new IllegalStateException("地址新增行数异常");
        return count;
    }
}
