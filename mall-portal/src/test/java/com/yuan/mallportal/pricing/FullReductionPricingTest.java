package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FullReductionPricingTest {
    private final PromotionPricingService service = new PromotionPricingService(new PricingService());

    @Test
    void comparesFullDecimalThresholdIncludingOneCentBoundary() {
        var rule = rule("100.50", "10.00");
        assertAmounts(service.calculateFullReduction(input("100.49", 1), rule), "100.49", "0.00", "100.49");
        assertAmounts(service.calculateFullReduction(input("100.50", 1), rule), "100.50", "10.00", "90.50");
    }

    @Test
    void reducesOnlyOnceEvenWhenAmountReachesTwoThresholds() {
        assertAmounts(service.calculateFullReduction(input("100.00", 2), rule("100.00", "10.00")),
                "200.00", "10.00", "190.00");
    }

    @Test
    void allowsEqualThresholdReductionWithoutProducingNegativeAmount() {
        assertAmounts(service.calculateFullReduction(input("100.00", 1), rule("100.00", "100.00")),
                "100.00", "100.00", "0.00");
    }

    @Test
    void rejectsInvalidAndOverDiscountedRules() {
        for (String invalid : new String[]{"0", "-0.01", "100.501", "10000000000000000.00"}) {
            assertThrows(IllegalArgumentException.class, () -> rule(invalid, "1.00"));
            assertThrows(IllegalArgumentException.class, () -> rule("100.00", invalid));
        }
        assertThrows(IllegalArgumentException.class, () -> rule("100.00", "100.01"));
        assertThrows(IllegalArgumentException.class, () -> new FullReductionRule(null, BigDecimal.ONE));
    }

    @Test
    void normalizesExactTrailingZerosInsteadOfRoundingRules() {
        var rule = rule("100.500", "10");
        assertEquals(new BigDecimal("100.50"), rule.thresholdAmount());
        assertEquals(new BigDecimal("10.00"), rule.reductionAmount());
    }

    @Test
    void keepsBasePriceValidationAndDoesNotDiscountZeroPrice() {
        var rule = rule("100.00", "10.00");
        assertAmounts(service.calculateFullReduction(input("0.00", 1), rule), "0.00", "0.00", "0.00");
        assertThrows(IllegalArgumentException.class,
                () -> service.calculateFullReduction(input("100.001", 1), rule));
        assertThrows(IllegalArgumentException.class, () -> service.calculateFullReduction(null, rule));
    }

    private static FullReductionRule rule(String threshold, String reduction) {
        return new FullReductionRule(new BigDecimal(threshold), new BigDecimal(reduction));
    }

    private static SkuPriceInput input(String price, int quantity) {
        return new SkuPriceInput(101, new BigDecimal(price), quantity);
    }

    private static void assertAmounts(PromotionResult result, String original, String reduction, String payable) {
        assertEquals(new BigDecimal(original), result.originalAmount());
        assertEquals(new BigDecimal(reduction), result.promotionAmount());
        assertEquals(new BigDecimal(payable), result.payableAmount());
        assertEquals(result.originalAmount(), result.promotionAmount().add(result.payableAmount()));
    }
}
