package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.mapper.MemberCartListMapper;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CartListService {
    private final MemberAccountService accounts;
    private final MemberCartListMapper mapper;

    public CartListService(MemberAccountService accounts, MemberCartListMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public List<CartItem> list(MemberIdentity identity) {
        var account = accounts.requireActiveAccount(identity);
        var rows = mapper.selectByMemberId(account.id());
        if (rows == null) {
            throw new IllegalStateException("购物车列表查询结果异常");
        }
        for (var row : rows) {
            if (row == null || row.id() <= 0 || row.memberId() != account.id()) {
                throw new IllegalStateException("购物车记录归属异常");
            }
        }
        return List.copyOf(rows);
    }
}
