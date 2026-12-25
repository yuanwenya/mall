package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.List;

/** Confirmed learning policy: 100 points per yuan, step/minimum 100, goods cap 20%. */
public class IntegrationPricingService {
    private static final long MINIMUM_POINTS = 100;
    private static final long POINT_STEP = 100;
    private static final BigDecimal POINTS_PER_YUAN = new BigDecimal("100");
    private static final BigDecimal MAX_RATIO = new BigDecimal("0.20");
    private final DiscountAllocator allocator;

    public IntegrationPricingService(DiscountAllocator allocator) {
        this.allocator = java.util.Objects.requireNonNull(allocator);
    }

    public IntegrationPricingResult preview(CouponCheckoutResult coupon,
                                             long availablePoints, long requestedPoints) {
        if (coupon == null || availablePoints < 0 || requestedPoints < 0) {
            throw new IllegalArgumentException("券后结果或积分数量无效");
        }
        if (requestedPoints != 0 && (requestedPoints < MINIMUM_POINTS || requestedPoints % POINT_STEP != 0)) {
            throw new IllegalArgumentException("使用积分至少100且必须是100的整数倍");
        }
        if (requestedPoints > availablePoints) {
            throw new IllegalArgumentException("可用积分不足");
        }
        List<DiscountBase> bases = coupon.lines().stream().map(line -> {
            if (line == null) {
                throw new IllegalArgumentException("券后商品行不能为空");
            }
            return new DiscountBase(line.skuId(), line.payableAmount());
        }).toList();
        var checked = allocator.allocate(bases, BigDecimal.ZERO);
        BigDecimal goodsAmount = checked.stream().map(DiscountShare::basisAmount)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        if (coupon.payableAmount() == null || goodsAmount.compareTo(coupon.payableAmount()) != 0) {
            throw new IllegalArgumentException("券后商品合计与行金额不一致");
        }
        BigDecimal deduction = BigDecimal.valueOf(requestedPoints).divide(POINTS_PER_YUAN).setScale(2);
        BigDecimal cap = goodsAmount.multiply(MAX_RATIO);
        if (deduction.compareTo(cap) > 0) {
            throw new IllegalArgumentException("积分抵扣超过券后商品金额的20%");
        }
        var shares = allocator.allocate(bases, deduction);
        BigDecimal payable = shares.stream().map(DiscountShare::payableAmount)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        if (goodsAmount.compareTo(deduction.add(payable)) != 0) {
            throw new IllegalStateException("积分抵扣金额汇总不一致");
        }
        return new IntegrationPricingResult(requestedPoints, goodsAmount, deduction, payable, shares);
    }
}
