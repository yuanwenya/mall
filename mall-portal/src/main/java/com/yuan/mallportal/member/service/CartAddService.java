package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.web.CartAddCommand;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Requires a trusted internal identity and a writable Spring-managed transaction. */
@Service
public class CartAddService {
    private final MemberCartAddMapper mapper;

    public CartAddService(MemberCartAddMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public CartItem add(MemberIdentity identity, CartAddCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("加购参数不能为空");
        }
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0
                || !"member".equals(identity.loginType())) {
            throw new MemberAccessRejectedException();
        }

        Long lockedMember = mapper.lockActiveMember(identity.id(), identity.authVersion());
        if (lockedMember == null) {
            throw new MemberAccessRejectedException();
        }
        if (lockedMember.longValue() != identity.id()) {
            throw new IllegalStateException("会员锁定结果不匹配");
        }

        CartItem before = mapper.selectItemForUpdate(identity.id(), command.skuId());
        if (before != null && (before.quantity() > 999 - command.quantity()
                || before.version() == Long.MAX_VALUE)) {
            throw new CartConflictException();
        }

        int changed;
        try {
            changed = before == null
                    ? mapper.insertItem(identity.id(), identity.authVersion(), command.skuId(), command.quantity())
                    : mapper.incrementQuantity(identity.id(), identity.authVersion(), command.skuId(), command.quantity());
        } catch (DuplicateKeyException ex) {
            throw new CartConflictException(ex);
        }
        if (changed == 0) {
            throw new CartConflictException();
        }
        if (changed != 1) {
            throw new IllegalStateException("购物车加购影响行数异常");
        }

        CartItem after = mapper.selectItemForUpdate(identity.id(), command.skuId());
        int expectedQuantity = before == null ? command.quantity() : before.quantity() + command.quantity();
        long expectedVersion = before == null ? 0 : before.version() + 1;
        if (after == null || after.id() <= 0 || after.memberId() != identity.id()
                || after.skuId() != command.skuId() || after.quantity() != expectedQuantity
                || after.version() != expectedVersion
                || after.checked() != (before == null ? 1 : before.checked())
                || (before != null && after.id() != before.id())) {
            throw new IllegalStateException("购物车加购结果不匹配");
        }
        return after;
    }
}
