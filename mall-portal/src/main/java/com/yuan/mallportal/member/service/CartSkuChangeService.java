package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.CartSkuChangeMapper;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.web.CartSkuChangeCommand;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartSkuChangeService {
    private final MemberCartAddMapper carts;
    private final CartSkuChangeMapper changes;

    public CartSkuChangeService(MemberCartAddMapper carts, CartSkuChangeMapper changes) {
        this.carts = carts;
        this.changes = changes;
    }

    @Transactional(rollbackFor = Exception.class)
    public CartItem change(MemberIdentity identity, CartSkuChangeCommand command) {
        if (command == null) throw new IllegalArgumentException("换规格参数不能为空");
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0
                || !"member".equals(identity.loginType())) throw new MemberAccessRejectedException();
        Long locked = carts.lockActiveMember(identity.id(), identity.authVersion());
        if (locked == null) throw new MemberAccessRejectedException();
        if (locked.longValue() != identity.id()) throw new IllegalStateException("会员锁定结果异常");
        var source = changes.selectOwnedItemForUpdate(identity.id(), command.cartItemId());
        if (source == null || source.version() != command.version()) throw new CartConflictException();
        if (changes.selectTargetProduct(source.skuId(), command.skuId()) == null) throw new CartConflictException();
        if (source.skuId() == command.skuId()) return source;

        var target = carts.selectItemForUpdate(identity.id(), command.skuId());
        if (target != null && (target.quantity() > 999 - source.quantity() || target.version() == Long.MAX_VALUE)) {
            throw new CartConflictException();
        }
        if (changes.deleteSource(identity.id(), source.id(), command.version()) != 1) throw new CartConflictException();
        int changed;
        try {
            changed = target == null
                    ? changes.insertTarget(identity.id(), identity.authVersion(), source.skuId(), command.skuId(),
                            source.quantity(), source.checked())
                    : carts.incrementQuantity(identity.id(), identity.authVersion(), command.skuId(), source.quantity());
        } catch (DuplicateKeyException ex) {
            throw new CartConflictException(ex);
        }
        if (changed != 1) throw new CartConflictException();
        var result = carts.selectItemForUpdate(identity.id(), command.skuId());
        int quantity = source.quantity() + (target == null ? 0 : target.quantity());
        long version = target == null ? 0 : target.version() + 1;
        int checked = target == null ? source.checked() : target.checked();
        if (result == null || result.id() <= 0 || result.memberId() != identity.id()
                || result.skuId() != command.skuId() || result.quantity() != quantity || result.version() != version
                || result.checked() != checked || (target != null && result.id() != target.id())
                || (target == null && result.id() == source.id())) {
            throw new IllegalStateException("换规格结果不匹配");
        }
        return result;
    }
}
