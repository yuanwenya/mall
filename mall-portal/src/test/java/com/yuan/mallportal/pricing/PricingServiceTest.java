package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PricingServiceTest {
    private final PricingService service = new PricingService();

    @Test
    void calculatesExactLineAmountsAndSubtotal() {
        var result = service.calculate(List.of(line(101, "19.90", 3), line(102, "0.10", 3)));
        assertEquals(new BigDecimal("59.70"), result.lines().get(0).lineAmount());
        assertEquals(new BigDecimal("0.30"), result.lines().get(1).lineAmount());
        assertEquals(new BigDecimal("60.00"), result.goodsAmount());
    }

    @Test
    void rejectsEmptyAndOversizedCheckout() {
        assertThrows(IllegalArgumentException.class, () -> service.calculate(List.of()));
        var inputs = new ArrayList<SkuPriceInput>();
        for (int i = 1; i <= 101; i++) inputs.add(line(i, "1.00", 1));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(inputs));
    }

    @Test
    void rejectsDuplicateSkuAndInvalidQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> service.calculate(List.of(line(101, "1.00", 1), line(101, "1.00", 2))));
        for (int quantity : new int[]{-1, 0, 1000}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.calculate(List.of(line(101, "1.00", quantity))));
        }
    }

    @Test
    void rejectsNegativeAndSubCentPricesButAcceptsTrailingZeros() {
        for (String price : new String[]{"-0.01", "19.901"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.calculate(List.of(line(101, price, 1))));
        }
        assertEquals(new BigDecimal("19.90"),
                service.calculate(List.of(line(101, "19.900", 1))).goodsAmount());
    }

    @Test
    void rejectsLineAndAggregateAmountsOutsideDatabaseRange() {
        assertThrows(IllegalArgumentException.class,
                () -> service.calculate(List.of(line(101, "9999999999999999.99", 2))));
        assertThrows(IllegalArgumentException.class,
                () -> service.calculate(List.of(line(101, "9999999999999999.99", 1), line(102, "0.01", 1))));
    }

    @Test
    void supportsFreeGoodsWithoutInventingMinimumPayment() {
        assertEquals(new BigDecimal("0.00"), service.calculate(List.of(line(101, "0.00", 2))).goodsAmount());
    }

    @Test
    void returnsStableUnmodifiableResultLines() {
        var inputs = new ArrayList<>(List.of(line(101, "1.00", 1)));
        var result = service.calculate(inputs);
        inputs.clear();
        assertEquals(1, result.lines().size());
        assertThrows(UnsupportedOperationException.class, () -> result.lines().clear());
    }

    private static SkuPriceInput line(long id, String price, int quantity) {
        return new SkuPriceInput(id, new BigDecimal(price), quantity);
    }
}
