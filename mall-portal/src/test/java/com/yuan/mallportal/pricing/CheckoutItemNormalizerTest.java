package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutItemNormalizerTest {
    private final CheckoutItemNormalizer normalizer = new CheckoutItemNormalizer();

    @Test
    void mergesDuplicatesAndPreservesFirstAppearanceOrder() {
        var result = normalizer.normalize(List.of(
                new SkuSelection(102, 1), new SkuSelection(101, 2), new SkuSelection(102, 3)));
        assertEquals(List.of(new SkuSelection(102, 4), new SkuSelection(101, 2)), result);
    }

    @Test
    void checksMergedQuantityRatherThanOnlyIndividualEntries() {
        assertEquals(List.of(new SkuSelection(101, 999)), normalizer.normalize(List.of(
                new SkuSelection(101, 500), new SkuSelection(101, 499))));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(List.of(
                new SkuSelection(101, 600), new SkuSelection(101, 400))));
    }

    @Test
    void rejectsInvalidSelectionsBeforeReturningAnyResult() {
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(null));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(List.of()));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(Arrays.asList((SkuSelection) null)));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(List.of(new SkuSelection(0, 1))));
        for (int quantity : new int[]{-1, 0, 1000}) {
            assertThrows(IllegalArgumentException.class,
                    () -> normalizer.normalize(List.of(new SkuSelection(101, quantity))));
        }
        var oversized = new ArrayList<SkuSelection>();
        for (int i = 0; i < 101; i++) oversized.add(new SkuSelection(101, 1));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(oversized));
    }

    @Test
    void returnsIndependentUnmodifiableResultsForEachCall() {
        var original = new ArrayList<>(List.of(new SkuSelection(101, 1)));
        var result = normalizer.normalize(original);
        original.clear();
        assertEquals(List.of(new SkuSelection(101, 1)), result);
        assertEquals(List.of(new SkuSelection(101, 2)),
                normalizer.normalize(List.of(new SkuSelection(101, 2))));
        assertThrows(UnsupportedOperationException.class, () -> result.clear());
    }

    @Test
    void normalizedQuantitiesCanFeedTheExistingPricingCore() {
        var selections = normalizer.normalize(List.of(new SkuSelection(101, 1), new SkuSelection(101, 2)));
        // Fixture price for this test only. Production price lookup is not connected yet.
        var inputs = selections.stream()
                .map(item -> new SkuPriceInput(item.skuId(), new BigDecimal("19.90"), item.quantity()))
                .toList();
        var result = new PricingService().calculate(inputs);
        assertEquals(1, result.lines().size());
        assertEquals(3, result.lines().get(0).quantity());
        assertEquals(new BigDecimal("59.70"), result.goodsAmount());
    }
}
