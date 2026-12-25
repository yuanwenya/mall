package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PromotionPricingServiceTest {
    private final PromotionPricingService service = new PromotionPricingService(new PricingService());
    private final TierPromotionRule rule = new TierPromotionRule(3, new BigDecimal("0.9"));

    @Test
    void belowThresholdKeepsOriginalPrice() {
        var result = service.calculateTier(input("19.90", 2), rule);
        assertAmounts(result, "39.80", "0.00", "39.80");
    }

    @Test
    void thresholdAppliesDiscountToTheWholeSkuLine() {
        var result = service.calculateTier(input("19.90", 3), rule);
        assertAmounts(result, "59.70", "5.97", "53.73");
        assertEquals(new BigDecimal("19.90"), result.originalUnitPrice());
    }

    @Test
    void roundsOnceOnTheLineInsteadOfRoundingEachUnitFirst() {
        assertAmounts(service.calculateTier(input("0.05", 3), rule), "0.15", "0.01", "0.14");
    }

    @Test
    void buyingTwoThresholdGroupsDoesNotApplyDiscountTwice() {
        assertAmounts(service.calculateTier(input("19.90", 6), rule), "119.40", "11.94", "107.46");
    }

    @Test
    void supportsNoDiscountAndZeroPriceWithoutNegativeAmounts() {
        assertAmounts(service.calculateTier(input("19.90", 3),
                new TierPromotionRule(3, BigDecimal.ONE)), "59.70", "0.00", "59.70");
        assertAmounts(service.calculateTier(input("0.00", 3), rule), "0.00", "0.00", "0.00");
    }

    @Test
    void validatesServerRuleAndReusesBaseMoneyValidation() {
        for (String bad : new String[]{"0", "-0.1", "1.01", "0.12345"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new TierPromotionRule(3, new BigDecimal(bad)));
        }
        assertThrows(IllegalArgumentException.class, () -> new TierPromotionRule(0, new BigDecimal("0.9")));
        assertThrows(IllegalArgumentException.class, () -> new TierPromotionRule(1000, new BigDecimal("0.9")));
        assertThrows(IllegalArgumentException.class, () -> service.calculateTier(input("19.901", 3), rule));
        assertThrows(IllegalArgumentException.class, () -> service.calculateTier(null, rule));
    }

    private static SkuPriceInput input(String price, int quantity) {
        return new SkuPriceInput(101, new BigDecimal(price), quantity);
    }

    private static void assertAmounts(PromotionResult result, String original, String discount, String payable) {
        assertEquals(new BigDecimal(original), result.originalAmount());
        assertEquals(new BigDecimal(discount), result.promotionAmount());
        assertEquals(new BigDecimal(payable), result.payableAmount());
        assertEquals(result.originalAmount(), result.promotionAmount().add(result.payableAmount()));
    }
}
