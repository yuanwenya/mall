package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Provisional learning policy: 6 yuan, free at 99 yuan after coupon and before points. */
public class FreightPricingService {
    private static final BigDecimal FEE = new BigDecimal("6.00");
    private static final BigDecimal FREE_THRESHOLD = new BigDecimal("99.00");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    public CheckoutAmountResult calculate(CouponCheckoutResult coupon, IntegrationPricingResult integration) {
        if (coupon == null || integration == null) {
            throw new IllegalArgumentException("券后和积分后计价结果不能为空");
        }
        BigDecimal couponGoods = money(coupon.payableAmount());
        BigDecimal integrationBasis = money(integration.couponPayableAmount());
        BigDecimal integrationDiscount = money(integration.integrationAmount());
        BigDecimal goodsPayable = money(integration.payableAmount());
        if (couponGoods.compareTo(integrationBasis) != 0
                || couponGoods.compareTo(integrationDiscount.add(goodsPayable)) != 0) {
            throw new IllegalArgumentException("券后与积分后金额阶段不一致");
        }
        BigDecimal freight = couponGoods.compareTo(FREE_THRESHOLD) >= 0
                ? new BigDecimal("0.00") : FEE;
        BigDecimal payable = money(goodsPayable.add(freight));
        return new CheckoutAmountResult(integration, freight, payable);
    }

    private static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("金额必须非负且不超过DECIMAL(18,2)范围");
        }
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("金额必须能精确到分", ex);
        }
    }
}
