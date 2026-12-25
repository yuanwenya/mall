package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

/** Internal pricing only: no member authorization, coupon status update or database access. */
public class CouponPricingService {
    private final CouponScopeService scopeService;
    private final DiscountAllocator allocator;
    private final Clock clock;

    public CouponPricingService(CouponScopeService scopeService, DiscountAllocator allocator, Clock clock) {
        this.scopeService = scopeService;
        this.allocator = allocator;
        this.clock = java.util.Objects.requireNonNull(clock);
    }

    public CouponCheckoutResult previewCheckout(List<PromotionResult> lines, MemberCoupon memberCoupon,
                                                 long currentMemberId, CouponDefinition definition) {
        CouponPricingResult coupon = preview(lines, memberCoupon, currentMemberId, definition);
        // Validate all line amounts, including those excluded by the coupon scope.
        var allBases = lines.stream()
                .map(line -> new DiscountBase(line.skuId(), line.payableAmount())).toList();
        var checked = allocator.allocate(allBases, BigDecimal.ZERO);
        Map<Long, BigDecimal> discounts = coupon.shares().stream().collect(
                Collectors.toMap(DiscountShare::skuId, DiscountShare::discountAmount));
        List<CouponCheckoutLine> resultLines = new ArrayList<>();
        BigDecimal before = new BigDecimal("0.00");
        BigDecimal discount = new BigDecimal("0.00");
        BigDecimal payable = new BigDecimal("0.00");
        for (DiscountShare line : checked) {
            BigDecimal lineDiscount = discounts.getOrDefault(line.skuId(), new BigDecimal("0.00"));
            BigDecimal after = line.basisAmount().subtract(lineDiscount);
            resultLines.add(new CouponCheckoutLine(line.skuId(), line.basisAmount(), lineDiscount, after));
            before = before.add(line.basisAmount());
            discount = discount.add(lineDiscount);
            payable = payable.add(after);
        }
        if (discount.compareTo(coupon.discountAmount()) != 0
                || before.compareTo(discount.add(payable)) != 0) {
            throw new IllegalStateException("整笔券优惠汇总不一致");
        }
        return new CouponCheckoutResult(resultLines, before, discount, payable);
    }

    public CouponPricingResult preview(List<PromotionResult> lines, MemberCoupon memberCoupon,
                                        long currentMemberId, CouponDefinition definition) {
        if (memberCoupon == null) {
            throw new IllegalArgumentException("会员领取券记录不能为空");
        }
        memberCoupon.requireOwnedAndAvailable(currentMemberId);
        if (definition == null || memberCoupon.couponId() != definition.id()) {
            throw new IllegalArgumentException("领取记录与券模板不匹配");
        }
        definition.validity().requireUsable(clock.instant());
        CouponAmountRule rule = definition.amountRule();
        List<DiscountBase> bases = scopeService.selectEligible(lines, definition.scope());
        if (bases.isEmpty()) {
            throw new IllegalArgumentException("当前商品不在券适用范围内");
        }
        // Reuse allocator validation to normalize and check eligible amounts before the threshold.
        var checked = allocator.allocate(bases, BigDecimal.ZERO);
        BigDecimal eligibleAmount = checked.stream().map(DiscountShare::basisAmount)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        if (eligibleAmount.compareTo(rule.minimumAmount()) < 0) {
            throw new IllegalArgumentException("券适用商品金额未达到使用门槛");
        }
        var shares = allocator.allocate(bases, rule.discountAmount());
        return new CouponPricingResult(eligibleAmount, rule.discountAmount(), shares);
    }
}
