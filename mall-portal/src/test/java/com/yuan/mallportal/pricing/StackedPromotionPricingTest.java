package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StackedPromotionPricingTest {
    private final PromotionPricingService service = new PromotionPricingService(new PricingService());

    private PromotionResult calculate(String price, int quantity, int minQuantity,
                                      String rate, String threshold, String reduction) {
        return service.calculateStacked(new SkuPriceInput(101, new BigDecimal(price), quantity),
                new TierPromotionRule(minQuantity, new BigDecimal(rate)),
                new FullReductionRule(new BigDecimal(threshold), new BigDecimal(reduction)));
    }

    @Test
    void checksThresholdAgainstDiscountedAmountRatherThanOriginal() {
        var result = calculate("100.00", 2, 2, "0.9", "200.00", "20.00");
        assertEquals(new BigDecimal("180.00"), result.payableAmount());
        assertTrue(result.steps().get(0).qualified());
        assertFalse(result.steps().get(1).qualified());
        assertEquals(new BigDecimal("180.00"), result.steps().get(1).beforeAmount());
    }

    @Test
    void performsOneReductionAfterDiscountAtExactThreshold() {
        var result = calculate("100.00", 2, 2, "0.9", "180.00", "20.00");
        assertEquals(new BigDecimal("160.00"), result.payableAmount());
        assertEquals(new BigDecimal("40.00"), result.promotionAmount());
        assertEquals(new BigDecimal("20.00"), result.steps().get(1).discountAmount());
        var larger = calculate("200.00", 2, 2, "0.9", "180.00", "20.00");
        assertEquals(new BigDecimal("340.00"), larger.payableAmount());
    }

    @Test
    void failedQuantityThresholdDoesNotPreventFullReduction() {
        var result = calculate("100.00", 2, 3, "0.9", "200.00", "20.00");
        assertFalse(result.steps().get(0).qualified());
        assertTrue(result.steps().get(1).qualified());
        assertEquals(new BigDecimal("180.00"), result.payableAmount());
    }

    @Test
    void roundsTierStageToCentsBeforeCheckingFullReduction() {
        var result = calculate("11.11", 1, 1, "0.9", "10.00", "1.00");
        assertEquals(new BigDecimal("10.00"), result.steps().get(0).afterAmount());
        assertTrue(result.steps().get(1).qualified());
        assertEquals(new BigDecimal("9.00"), result.payableAmount());
    }

    @Test
    void keepsEveryStepLinkedAndAmountsConserved() {
        var result = calculate("19.90", 3, 3, "0.9", "50.00", "10.00");
        BigDecimal cursor = result.originalAmount();
        BigDecimal totalDiscount = new BigDecimal("0.00");
        for (var step : result.steps()) {
            assertEquals(cursor, step.beforeAmount());
            assertEquals(step.beforeAmount(), step.discountAmount().add(step.afterAmount()));
            assertTrue(step.afterAmount().signum() >= 0);
            totalDiscount = totalDiscount.add(step.discountAmount());
            cursor = step.afterAmount();
        }
        assertEquals(result.payableAmount(), cursor);
        assertEquals(result.promotionAmount(), totalDiscount);
        assertEquals(result.originalAmount(), totalDiscount.add(cursor));
        assertThrows(UnsupportedOperationException.class, () -> result.steps().clear());
    }

    @Test
    void supportsNoActivitiesAndZeroFinalAmount() {
        var input = new SkuPriceInput(101, new BigDecimal("100.00"), 1);
        var ordinary = service.calculateStacked(input, null, null);
        assertEquals(new BigDecimal("100.00"), ordinary.payableAmount());
        assertTrue(ordinary.steps().isEmpty());
        var zero = calculate("100.00", 1, 1, "0.9", "90.00", "90.00");
        assertEquals(new BigDecimal("0.00"), zero.payableAmount());
        assertThrows(IllegalArgumentException.class, () -> service.calculateStacked(null, null, null));
    }
}
