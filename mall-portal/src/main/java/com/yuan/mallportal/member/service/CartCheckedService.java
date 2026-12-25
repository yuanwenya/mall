package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.CartConflictException;
import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.CartCheckedMapper;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.web.CartCheckedCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartCheckedService {
    private final MemberCartAddMapper members;
    private final CartCheckedMapper mapper;

    public CartCheckedService(MemberCartAddMapper members, CartCheckedMapper mapper) {
        this.members = members;
        this.mapper = mapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public CartItem change(MemberIdentity identity, CartCheckedCommand command) {
        if (command == null) throw new IllegalArgumentException("勾选参数不能为空");
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0
                || !"member".equals(identity.loginType())) throw new MemberAccessRejectedException();
        Long locked = members.lockActiveMember(identity.id(), identity.authVersion());
        if (locked == null) throw new MemberAccessRejectedException();
        if (locked.longValue() != identity.id()) throw new IllegalStateException("会员锁定结果异常");
        var row = mapper.selectOwnedForUpdate(identity.id(), command.cartItemId());
        if (row == null || row.version() != command.version()) throw new CartConflictException();
        if (row.checked() == command.checked()) return row;
        if (row.version() == Long.MAX_VALUE) throw new CartConflictException();
        if (mapper.updateChecked(identity.id(), identity.authVersion(), row.id(), command.checked(), command.version()) != 1) {
            throw new CartConflictException();
        }
        var result = mapper.selectOwnedForUpdate(identity.id(), row.id());
        var expected = new CartItem(row.id(), row.memberId(), row.skuId(), row.quantity(),
                command.checked(), row.version() + 1);
        if (!expected.equals(result)) throw new IllegalStateException("购物车勾选结果不匹配");
        return result;
    }
}
