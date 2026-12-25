package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.mapper.MemberCouponMapper;
import com.yuan.mallportal.pricing.*;
import java.time.ZoneOffset;
import java.util.HashSet;
import org.springframework.stereotype.Service;

/** Read layer for a trusted current member; does not claim, reserve or consume a coupon. */
@Service
public class MemberCouponReadService {
    public record LoadedCoupon(MemberCoupon memberCoupon, CouponDefinition definition) { }
    private final MemberCouponMapper mapper;

    public MemberCouponReadService(MemberCouponMapper mapper) { this.mapper = mapper; }

    public LoadedCoupon loadOwnedAvailable(long memberCouponId, long currentMemberId) {
        if (memberCouponId <= 0 || currentMemberId <= 0) {
            throw new IllegalArgumentException("领券记录ID或当前会员无效");
        }
        var claimed = mapper.selectOwnedCoupon(memberCouponId, currentMemberId);
        if (claimed == null) throw new IllegalArgumentException("会员券不存在或不可使用");
        if (claimed.id() != memberCouponId || claimed.memberId() != currentMemberId) {
            throw new IllegalStateException("会员券查询结果不匹配");
        }
        claimed.requireOwnedAndAvailable(currentMemberId);
        var row = mapper.selectTemplate(claimed.couponId());
        if (row == null || row.id() != claimed.couponId() || (row.enabled() != 0 && row.enabled() != 1)
                || row.startsAtUtc() == null || row.expiresAtUtc() == null) {
            throw new IllegalStateException("券模板查询结果无效");
        }
        var skuIds = mapper.selectSkuIds(row.id());
        if (skuIds == null || new HashSet<>(skuIds).size() != skuIds.size()) {
            throw new IllegalStateException("券SKU范围查询结果无效");
        }
        try {
            var scope = new CouponScope(CouponScope.Type.valueOf(row.scopeType()), new HashSet<>(skuIds));
            var amount = new CouponAmountRule(row.minimumAmount(), row.discountAmount());
            var validity = new CouponValidity(row.enabled() == 1, row.startsAtUtc().toInstant(ZoneOffset.UTC),
                    row.expiresAtUtc().toInstant(ZoneOffset.UTC));
            return new LoadedCoupon(claimed, new CouponDefinition(row.id(), scope, amount, validity));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new IllegalStateException("数据库券模板规则无效", ex);
        }
    }
}
