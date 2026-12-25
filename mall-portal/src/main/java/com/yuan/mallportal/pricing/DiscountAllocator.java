package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Largest-remainder allocation in integer cents; this class does not authorize a coupon. */
public class DiscountAllocator {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    public List<DiscountShare> allocate(List<DiscountBase> inputs, BigDecimal discountAmount) {
        if (inputs == null || inputs.isEmpty() || inputs.size() > 100) {
            throw new IllegalArgumentException("分摊商品行数必须在1到100之间");
        }
        BigInteger discount = cents(discountAmount);
        List<DiscountBase> bases = new ArrayList<>(inputs);
        List<BigInteger> weights = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        BigInteger total = BigInteger.ZERO;
        for (DiscountBase base : bases) {
            if (base == null || base.skuId() <= 0 || !seen.add(base.skuId())) {
                throw new IllegalArgumentException("分摊SKU必须有效且不重复");
            }
            BigInteger weight = cents(base.amount());
            weights.add(weight);
            total = total.add(weight);
        }
        if (total.compareTo(cents(MAX_AMOUNT)) > 0 || discount.compareTo(total) > 0) {
            throw new IllegalArgumentException("分摊总额超范围或优惠超过可抵扣金额");
        }
        List<BigInteger> shares = new ArrayList<>();
        List<Remainder> remainders = new ArrayList<>();
        BigInteger assigned = BigInteger.ZERO;
        for (int i = 0; i < bases.size(); i++) {
            BigInteger[] division = total.signum() == 0
                    ? new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO}
                    : discount.multiply(weights.get(i)).divideAndRemainder(total);
            shares.add(division[0]);
            assigned = assigned.add(division[0]);
            remainders.add(new Remainder(i, bases.get(i).skuId(), division[1]));
        }
        remainders.sort(Comparator.comparing(Remainder::value).reversed()
                .thenComparingLong(Remainder::skuId));
        int remaining = discount.subtract(assigned).intValueExact();
        for (int i = 0; i < remaining; i++) {
            int index = remainders.get(i).index();
            shares.set(index, shares.get(index).add(BigInteger.ONE));
        }
        List<DiscountShare> results = new ArrayList<>();
        for (int i = 0; i < bases.size(); i++) {
            BigInteger basis = weights.get(i);
            BigInteger share = shares.get(i);
            results.add(new DiscountShare(bases.get(i).skuId(), money(basis),
                    money(share), money(basis.subtract(share))));
        }
        return List.copyOf(results);
    }

    private static BigInteger cents(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("金额必须非负且不超过DECIMAL(18,2)范围");
        }
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2).toBigIntegerExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("分摊金额必须能够精确到分", ex);
        }
    }

    private static BigDecimal money(BigInteger cents) {
        return new BigDecimal(cents, 2);
    }

    private record Remainder(int index, long skuId, BigInteger value) {
    }
}
