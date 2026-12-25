package com.yuan.mallportal.member.service;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.pricing.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class CouponCandidateService {
    private final MemberCouponQueryService queries;
    private final MemberCouponReadService coupons;
    private final CouponPricingService pricing;
    public CouponCandidateService(MemberCouponQueryService queries, MemberCouponReadService coupons, CouponPricingService pricing) {
        this.queries = queries; this.coupons = coupons; this.pricing = pricing;
    }
    public CouponCandidatePage list(MemberIdentity identity, List<PromotionResult> lines, Integer pageNum, Integer pageSize) {
        if (lines == null || lines.isEmpty()) throw new IllegalStateException("确认单商品行缺失");
        var page = queries.list(identity, pageNum, pageSize);
        var result = new ArrayList<MemberCouponListItem>();
        for (var item : page.items()) {
            if (item.memberCouponId() <= 0 || item.state() == null) throw new IllegalStateException("会员券数据无效");
            if (item.state() != MemberCoupon.State.AVAILABLE) continue;
            try {
                var loaded = coupons.loadOwnedAvailable(item.memberCouponId(), identity.id());
                pricing.preview(lines, loaded.memberCoupon(), identity.id(), loaded.definition());
                result.add(item);
            } catch (IllegalArgumentException unavailable) {
                // Expected business ineligibility; infrastructure/data errors must propagate.
            }
        }
        return new CouponCandidatePage(result, page.total(), page.pageNum(), page.pageSize());
    }
}
