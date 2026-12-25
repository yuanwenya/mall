package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.mapper.MemberCartRemoveMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.util.List;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartRemoveService {
    private final MemberCartAddMapper memberLocks;
    private final MemberCartRemoveMapper mapper;

    public CartRemoveService(MemberCartAddMapper memberLocks, MemberCartRemoveMapper mapper) {
        this.memberLocks = memberLocks;
        this.mapper = mapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public int delete(MemberIdentity identity, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请选择要删除的购物车记录");
        }
        var normalized = new TreeSet<Long>();
        for (Long id : ids) {
            if (id == null || id <= 0) throw new IllegalArgumentException("购物车记录编号必须为正整数");
            normalized.add(id);
        }
        lockMember(identity);
        int changed = mapper.softDeleteByIds(identity.id(), List.copyOf(normalized));
        if (changed < 0 || changed > normalized.size()) {
            throw new IllegalStateException("购物车删除影响行数异常");
        }
        return changed;
    }

    @Transactional(rollbackFor = Exception.class)
    public int clear(MemberIdentity identity) {
        lockMember(identity);
        int changed = mapper.softDeleteAll(identity.id());
        if (changed < 0) throw new IllegalStateException("购物车清空影响行数异常");
        return changed;
    }

    private void lockMember(MemberIdentity identity) {
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0
                || !"member".equals(identity.loginType())) {
            throw new MemberAccessRejectedException();
        }
        Long locked = memberLocks.lockActiveMember(identity.id(), identity.authVersion());
        if (locked == null) throw new MemberAccessRejectedException();
        if (locked.longValue() != identity.id()) throw new IllegalStateException("会员锁定结果不匹配");
    }
}
