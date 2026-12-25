package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.mapper.MemberCouponQueryMapper;
import com.yuan.mallportal.member.model.MemberCouponPage;
import com.yuan.mallportal.member.model.MemberIdentity;
import org.springframework.stereotype.Service;

@Service
public class MemberCouponQueryService {
    private final MemberAccountService accounts;
    private final MemberCouponQueryMapper mapper;

    public MemberCouponQueryService(MemberAccountService accounts, MemberCouponQueryMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public MemberCouponPage list(MemberIdentity identity, Integer pageNum, Integer pageSize) {
        int page = pageNum == null ? 1 : pageNum;
        int size = pageSize == null ? 20 : pageSize;
        if (page < 1 || size < 1 || size > 100) throw new IllegalArgumentException("分页参数无效");
        var account = accounts.requireActiveAccount(identity);
        long offset = ((long) page - 1) * size;
        long total = mapper.countOwned(account.id());
        var items = mapper.selectOwnedPage(account.id(), offset, size);
        if (total < 0 || items == null || items.size() > size || items.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalStateException("会员券分页查询结果无效");
        }
        return new MemberCouponPage(items, total, page, size);
    }
}
