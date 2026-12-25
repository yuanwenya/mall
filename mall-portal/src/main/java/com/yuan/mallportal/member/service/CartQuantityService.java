package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.mapper.MemberCartWriteMapper;
import com.yuan.mallportal.member.model.CartQuantityChange;
import com.yuan.mallportal.member.model.MemberIdentity;
import org.springframework.stereotype.Service;

/** Single conditional write; requires a writable connection before runtime/API wiring. */
@Service
public class CartQuantityService {
    private final MemberAccountService accounts;
    private final MemberCartWriteMapper mapper;
    public CartQuantityService(MemberAccountService accounts, MemberCartWriteMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public CartQuantityChange change(MemberIdentity identity, long cartItemId, int quantity, long expectedVersion) {
        if (cartItemId <= 0 || quantity < 1 || quantity > 999 || expectedVersion < 0 || expectedVersion == Long.MAX_VALUE) {
            throw new IllegalArgumentException("购物车数量或版本参数无效");
        }
        var account = accounts.requireActiveAccount(identity);
        int changed = mapper.updateQuantity(cartItemId, account.id(), account.authVersion(), quantity, expectedVersion);
        if (changed == 0) throw new CartConflictException();
        if (changed != 1) throw new IllegalStateException("购物车更新行数异常");
        return new CartQuantityChange(cartItemId, quantity, expectedVersion + 1);
    }
}
