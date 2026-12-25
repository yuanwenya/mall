package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAddressNotFoundException;
import com.yuan.mallportal.member.mapper.MemberAddressMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.model.MemberReceiveAddress;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MemberAddressService {
    private final MemberAccountService accounts;
    private final MemberAddressMapper mapper;

    public MemberAddressService(MemberAccountService accounts, MemberAddressMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public List<MemberReceiveAddress> list(MemberIdentity identity) {
        var member = accounts.requireActiveAccount(identity);
        var rows = mapper.selectByMemberId(member.id());
        if (rows == null) throw new IllegalStateException("地址查询结果异常");
        for (var row : rows) validate(row, member.id());
        return List.copyOf(rows);
    }

    public MemberReceiveAddress getItem(MemberIdentity identity, long id) {
        if (id <= 0) throw new IllegalArgumentException("地址编号无效");
        var member = accounts.requireActiveAccount(identity);
        var row = mapper.selectOwned(member.id(), id);
        if (row == null) throw new MemberAddressNotFoundException();
        validate(row, member.id());
        if (row.id() != id) throw new IllegalStateException("地址编号不匹配");
        return row;
    }

    private void validate(MemberReceiveAddress row, long memberId) {
        if (row == null || row.id() <= 0 || row.memberId() != memberId
                || (row.defaultStatus() != 0 && row.defaultStatus() != 1)
                || blank(row.name()) || blank(row.phoneNumber()) || row.postCode() == null
                || blank(row.province()) || blank(row.city()) || blank(row.region()) || blank(row.detailAddress())) {
            throw new IllegalStateException("收货地址数据或归属异常");
        }
    }

    private boolean blank(String value) { return value == null || value.isBlank(); }
}
