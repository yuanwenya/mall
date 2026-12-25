package com.yuan.mallportal.pricing;

import com.yuan.mallportal.mapper.CheckoutPromotionMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutPromotionTest {
    @Test
    void onlyParticipatingSkuIsDiscountedInMixedCheckout() {
        var result = service(ids -> List.of(rule(101))).previewPromotions(
                List.of(new SkuSelection(101, 3), new SkuSelection(102, 3)));
        assertEquals(new BigDecimal("5.97"), result.lines().get(0).promotionAmount());
        assertEquals(new BigDecimal("0.00"), result.lines().get(1).promotionAmount());
        assertEquals(new BigDecimal("30.00"), result.lines().get(1).payableAmount());
        assertEquals(new BigDecimal("89.70"), result.originalAmount());
        assertEquals(new BigDecimal("83.73"), result.payableAmount());
        assertEquals(result.originalAmount(), result.promotionAmount().add(result.payableAmount()));
    }

    @Test
    void emptyActiveRulesUseOrdinaryPrices() {
        var result = service(ids -> List.of()).previewPromotions(List.of(new SkuSelection(101, 3)));
        assertEquals(new BigDecimal("59.70"), result.payableAmount());
        assertEquals(new BigDecimal("0.00"), result.promotionAmount());
    }

    @Test
    void nonParticipantQuantityCannotCompleteAnotherSkusThreshold() {
        var result = service(ids -> List.of(rule(101))).previewPromotions(
                List.of(new SkuSelection(101, 2), new SkuSelection(102, 1)));
        assertEquals(new BigDecimal("0.00"), result.promotionAmount());
        assertEquals(new BigDecimal("49.80"), result.payableAmount());
    }

    @Test
    void mergesDuplicateSelectionsBeforeApplyingRule() {
        var result = service(ids -> {
            assertEquals(List.of(101L), ids);
            return List.of(rule(101));
        }).previewPromotions(List.of(new SkuSelection(101, 1), new SkuSelection(101, 2)));
        assertEquals(1, result.lines().size());
        assertEquals(3, result.lines().get(0).quantity());
        assertEquals(new BigDecimal("53.73"), result.payableAmount());
    }

    @Test
    void rejectsAmbiguousUnrelatedAndInvalidServerRules() {
        var choices = List.of(new SkuSelection(101, 3));
        assertThrows(IllegalStateException.class,
                () -> service(ids -> List.of(rule(101), rule(101))).previewPromotions(choices));
        assertThrows(IllegalStateException.class,
                () -> service(ids -> List.of(rule(999))).previewPromotions(choices));
        assertThrows(IllegalStateException.class, () -> service(ids -> List.of(
                new SkuPromotion(1, 101, PromotionType.TIER_DISCOUNT, 3,
                        new BigDecimal("1.1"), null, null))).previewPromotions(choices));
    }

    @Test
    void doesNotSilentlyTreatPromotionStorageFailureAsNoActivity() {
        var service = service(ids -> { throw new IllegalStateException("storage unavailable"); });
        var choices = List.of(new SkuSelection(101, 3));
        assertThrows(IllegalStateException.class, () -> service.previewPromotions(choices));
        assertEquals(new BigDecimal("59.70"), service.previewGoods(choices).goodsAmount());
    }

    @Test
    void dispatchesDifferentTypesWithoutStacking() {
        var result = service(ids -> List.of(rule(101), fullRule())).previewPromotions(
                List.of(new SkuSelection(101, 3), new SkuSelection(102, 20)));
        assertEquals(new BigDecimal("5.97"), result.lines().get(0).promotionAmount());
        assertEquals(new BigDecimal("10.00"), result.lines().get(1).promotionAmount());
        assertEquals(new BigDecimal("259.70"), result.originalAmount());
        assertEquals(new BigDecimal("15.97"), result.promotionAmount());
        assertEquals(new BigDecimal("243.73"), result.payableAmount());
    }

    @Test
    void fullReductionUsesOnlyItsOwnSkusAmount() {
        var result = service(ids -> List.of(fullRule())).previewPromotions(
                List.of(new SkuSelection(101, 3), new SkuSelection(102, 5)));
        assertEquals(new BigDecimal("109.70"), result.payableAmount());
        assertEquals(new BigDecimal("0.00"), result.promotionAmount());
    }

    @Test
    void rejectsMissingTypeAndMixedOrMissingFields() {
        var invalid = List.of(
                new SkuPromotion(1, 101, null, 3, new BigDecimal("0.9"), null, null),
                new SkuPromotion(1, 101, PromotionType.TIER_DISCOUNT, null, new BigDecimal("0.9"), null, null),
                new SkuPromotion(1, 101, PromotionType.TIER_DISCOUNT, 3, new BigDecimal("0.9"), BigDecimal.TEN, null),
                new SkuPromotion(1, 101, PromotionType.FULL_REDUCTION, 3, null, BigDecimal.TEN, BigDecimal.ONE),
                new SkuPromotion(1, 101, PromotionType.FULL_REDUCTION, null, null, null, BigDecimal.ONE),
                new SkuPromotion(1, 101, PromotionType.FULL_REDUCTION, null, null, BigDecimal.ONE, BigDecimal.TEN));
        for (var rule : invalid) {
            assertThrows(IllegalStateException.class, () -> service(ids -> List.of(rule))
                    .previewPromotions(List.of(new SkuSelection(101, 3))));
        }
    }

    @Test
    void sameSkuCanStackTwoTypesRegardlessOfDatabaseRowOrder() {
        var tier = rule(101);
        var full = new SkuPromotion(2, 101, PromotionType.FULL_REDUCTION, null, null,
                new BigDecimal("50.00"), new BigDecimal("10.00"));
        var choices = List.of(new SkuSelection(101, 1), new SkuSelection(101, 2));
        var first = service(ids -> List.of(tier, full)).previewPromotions(choices);
        var reversed = service(ids -> List.of(full, tier)).previewPromotions(choices);
        assertEquals(first, reversed);
        assertEquals(new BigDecimal("43.73"), first.payableAmount());
        assertEquals(new BigDecimal("15.97"), first.promotionAmount());
        assertEquals(List.of(PromotionType.TIER_DISCOUNT, PromotionType.FULL_REDUCTION),
                first.lines().get(0).steps().stream().map(PromotionStep::type).toList());
    }

    @Test
    void rejectsDuplicateFullReductionInsteadOfApplyingItTwice() {
        var choices = List.of(new SkuSelection(102, 20));
        assertThrows(IllegalStateException.class,
                () -> service(ids -> List.of(fullRule(), fullRule())).previewPromotions(choices));
    }

    private static SkuPromotion fullRule() {
        return new SkuPromotion(2, 102, PromotionType.FULL_REDUCTION, null, null,
                new BigDecimal("100.00"), new BigDecimal("10.00"));
    }

    private static SkuPromotion rule(long id) {
        return new SkuPromotion(1, id, PromotionType.TIER_DISCOUNT, 3, new BigDecimal("0.9"), null, null);
    }

    private static CheckoutService service(CheckoutPromotionMapper mapper) {
        var pricing = new PricingService();
        return new CheckoutService(new CheckoutItemNormalizer(),
                ids -> ids.stream().map(id -> new SkuQuote(id,
                        new BigDecimal(id == 101 ? "19.90" : "10.00"), 100)).toList(),
                pricing, mapper, new PromotionPricingService(pricing));
    }
}
