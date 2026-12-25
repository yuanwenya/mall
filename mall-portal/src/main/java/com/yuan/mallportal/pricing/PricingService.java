package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PricingService {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    public PricingResult calculate(List<SkuPriceInput> inputs) {
        if (inputs == null || inputs.isEmpty() || inputs.size() > 100) {
            throw new IllegalArgumentException("结算商品行数必须在1到100之间");
        }
        Set<Long> seen = new HashSet<>();
        List<PricedOrderLine> lines = new ArrayList<>();
        BigDecimal goodsAmount = new BigDecimal("0.00");
        for (SkuPriceInput input : inputs) {
            if (input == null || input.skuId() <= 0) {
                throw new IllegalArgumentException("SKU不能为空且id必须大于0");
            }
            if (!seen.add(input.skuId())) {
                throw new IllegalArgumentException("计价前必须合并重复SKU");
            }
            if (input.quantity() < 1 || input.quantity() > 999) {
                throw new IllegalArgumentException("每个SKU购买数量必须在1到999之间");
            }
            BigDecimal unitPrice = money(input.unitPrice());
            BigDecimal lineAmount = money(unitPrice.multiply(BigDecimal.valueOf(input.quantity())));
            goodsAmount = money(goodsAmount.add(lineAmount));
            lines.add(new PricedOrderLine(input.skuId(), unitPrice, input.quantity(), lineAmount));
        }
        return new PricingResult(lines, goodsAmount);
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("金额必须非负且不超过DECIMAL(18,2)范围");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("金额必须能够精确到分", ex);
        }
    }
}
