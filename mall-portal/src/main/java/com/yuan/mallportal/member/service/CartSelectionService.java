package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.mapper.MemberCartMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.model.CartCheckoutSnapshot;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CartSelectionService {
    private final MemberAccountService accounts;
    private final MemberCartMapper mapper;
    public CartSelectionService(MemberAccountService accounts, MemberCartMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    public List<SkuSelection> loadSelected(MemberIdentity identity) {
        return loadSnapshot(identity).items();
    }

    public CartCheckoutSnapshot loadSnapshot(MemberIdentity identity) {
        var account = accounts.requireActiveAccount(identity);
        var rows = mapper.selectChecked(account.id());
        if (rows == null) throw new IllegalStateException("购物车查询结果无效");
        if (rows.isEmpty()) throw new IllegalArgumentException("请先勾选购物车商品");
        if (rows.size() > 100) throw new IllegalArgumentException("一次最多结算100种SKU");
        var skuIds = new HashSet<Long>();
        var selections = new ArrayList<SkuSelection>();
        for (var row : rows) {
            if (row == null || row.id() <= 0 || row.memberId() != account.id() || row.skuId() <= 0
                    || row.checked() != 1 || row.quantity() < 1 || row.quantity() > 999 || row.version() < 0
                    || !skuIds.add(row.skuId())) {
                throw new IllegalStateException("购物车记录无效");
            }
            selections.add(new SkuSelection(row.skuId(), row.quantity()));
        }
        return new CartCheckoutSnapshot(account, selections);
    }
}
