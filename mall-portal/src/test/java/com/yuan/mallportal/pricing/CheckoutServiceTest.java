package com.yuan.mallportal.pricing;

import com.yuan.mallportal.mapper.CheckoutSkuMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutServiceTest {
    @Test
    void batchesMergedIdsAndMatchesPricesByIdRatherThanRowOrder() {
        AtomicInteger calls = new AtomicInteger();
        CheckoutSkuMapper mapper = ids -> {
            calls.incrementAndGet();
            assertEquals(List.of(101L, 102L), ids);
            return List.of(quote(102, "0.10", 10), quote(101, "19.90", 10));
        };
        var result = service(mapper).previewGoods(List.of(
                new SkuSelection(101, 1), new SkuSelection(102, 3), new SkuSelection(101, 2)));
        assertEquals(1, calls.get());
        assertEquals(new BigDecimal("60.00"), result.goodsAmount());
        assertEquals(101L, result.lines().get(0).skuId());
        assertEquals(new BigDecimal("59.70"), result.lines().get(0).lineAmount());
    }

    @Test
    void rejectsWholePreviewWhenAnySelectedSkuIsMissing() {
        var service = service(ids -> List.of(quote(101, "1.00", 10)));
        assertThrows(IllegalArgumentException.class, () -> service.previewGoods(
                List.of(new SkuSelection(101, 1), new SkuSelection(102, 1))));
    }

    @Test
    void comparesMergedQuantityAgainstAvailableStock() {
        var service = service(ids -> List.of(quote(101, "1.00", 5)));
        assertThrows(IllegalArgumentException.class, () -> service.previewGoods(
                List.of(new SkuSelection(101, 3), new SkuSelection(101, 3))));
        assertEquals(new BigDecimal("5.00"),
                service.previewGoods(List.of(new SkuSelection(101, 5))).goodsAmount());
    }

    @Test
    void readsCurrentServerPriceAgainForEveryPreview() {
        AtomicReference<String> currentPrice = new AtomicReference<>("19.90");
        var service = service(ids -> List.of(quote(101, currentPrice.get(), 10)));
        assertEquals(new BigDecimal("19.90"),
                service.previewGoods(List.of(new SkuSelection(101, 1))).goodsAmount());
        currentPrice.set("21.00");
        assertEquals(new BigDecimal("21.00"),
                service.previewGoods(List.of(new SkuSelection(101, 1))).goodsAmount());
    }

    @Test
    void validatesChoicesBeforeQueryAndRejectsMalformedServerRows() {
        var service = service(ids -> { throw new AssertionError("Mapper should not run"); });
        assertThrows(IllegalArgumentException.class,
                () -> service.previewGoods(List.of(new SkuSelection(101, 0))));
        assertThrows(IllegalStateException.class, () -> service(ids -> List.of(
                quote(101, "1.00", 10), quote(101, "1.00", 10)))
                .previewGoods(List.of(new SkuSelection(101, 1))));
    }

    private static CheckoutService service(CheckoutSkuMapper mapper) {
        var pricing = new PricingService();
        return new CheckoutService(new CheckoutItemNormalizer(), mapper, pricing,
                ids -> List.of(), new PromotionPricingService(pricing));
    }

    private static SkuQuote quote(long id, String price, int available) {
        return new SkuQuote(id, new BigDecimal(price), available);
    }
}
