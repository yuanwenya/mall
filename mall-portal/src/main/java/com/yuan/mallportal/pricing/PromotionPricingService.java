package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class PromotionPricingService {
    private final PricingService pricingService;

    public PromotionPricingService(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    public PromotionResult calculateTier(SkuPriceInput input, TierPromotionRule rule) {
        if (input == null || rule == null) {
            throw new IllegalArgumentException("计价输入和促销规则不能为空");
        }
        return calculateStacked(input, rule, null);
    }

    public PromotionResult calculateFullReduction(SkuPriceInput input, FullReductionRule rule) {
        if (input == null || rule == null) {
            throw new IllegalArgumentException("计价输入和促销规则不能为空");
        }
        return calculateStacked(input, null, rule);
    }

    /** Fixed policy: tier discount first, then one reduction based on the rounded remainder. */
    public PromotionResult calculateStacked(SkuPriceInput input, TierPromotionRule tier,
                                             FullReductionRule full) {
        if (input == null) {
            throw new IllegalArgumentException("计价输入不能为空");
        }
        PricedOrderLine line = pricingService.calculate(List.of(input)).lines().get(0);
        BigDecimal original = line.lineAmount();
        BigDecimal current = original;
        List<PromotionStep> steps = new ArrayList<>();
        if (tier != null) {
            boolean qualified = line.quantity() >= tier.minQuantity();
            BigDecimal after = qualified
                    ? current.multiply(tier.discountRate()).setScale(2, RoundingMode.HALF_UP)
                    : current;
            steps.add(new PromotionStep(PromotionType.TIER_DISCOUNT, qualified,
                    current, current.subtract(after), after));
            current = after;
        }
        if (full != null) {
            boolean qualified = current.compareTo(full.thresholdAmount()) >= 0;
            BigDecimal discount = qualified ? full.reductionAmount() : new BigDecimal("0.00");
            BigDecimal after = current.subtract(discount);
            steps.add(new PromotionStep(PromotionType.FULL_REDUCTION, qualified,
                    current, discount, after));
            current = after;
        }
        return new PromotionResult(line.skuId(), line.quantity(), line.unitPrice(),
                original, original.subtract(current), current, steps);
    }
}
