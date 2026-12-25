package com.yuan.mallportal.pricing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Selects candidates only; does not authorize a coupon or decide its discount. */
public class CouponScopeService {
    public List<DiscountBase> selectEligible(List<PromotionResult> lines, CouponScope scope) {
        if (lines == null || lines.isEmpty() || lines.size() > 100 || scope == null) {
            throw new IllegalArgumentException("商品行或券适用范围无效");
        }
        Set<Long> seen = new HashSet<>();
        List<DiscountBase> eligible = new ArrayList<>();
        for (PromotionResult line : lines) {
            if (line == null || line.skuId() <= 0 || !seen.add(line.skuId())
                    || line.payableAmount() == null || line.payableAmount().signum() < 0) {
                throw new IllegalArgumentException("促销后商品行无效或重复");
            }
            boolean included = scope.type() == CouponScope.Type.ALL
                    || scope.skuIds().contains(line.skuId());
            if (included) {
                eligible.add(new DiscountBase(line.skuId(), line.payableAmount()));
            }
        }
        return List.copyOf(eligible);
    }
}
