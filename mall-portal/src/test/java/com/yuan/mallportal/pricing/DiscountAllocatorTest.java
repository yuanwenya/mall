package com.yuan.mallportal.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiscountAllocatorTest {
    private final DiscountAllocator allocator = new DiscountAllocator();

    private DiscountBase base(long id, String amount) {
        return new DiscountBase(id, new BigDecimal(amount));
    }

    @Test
    void distributesUnequalAmountsAndConservesTheExactDiscount() {
        var result = allocator.allocate(List.of(base(101, "43.73"), base(102, "20.00")),
                new BigDecimal("10.00"));
        assertEquals(new BigDecimal("6.86"), result.get(0).discountAmount());
        assertEquals(new BigDecimal("3.14"), result.get(1).discountAmount());
        assertEquals(new BigDecimal("36.87"), result.get(0).payableAmount());
        assertEquals(new BigDecimal("16.86"), result.get(1).payableAmount());
    }

    @Test
    void usesSkuIdForEqualRemaindersWithoutChangingOutputOrder() {
        var inputs = List.of(base(103, "1.00"), base(101, "1.00"), base(102, "1.00"));
        var result = allocator.allocate(inputs, new BigDecimal("0.01"));
        assertEquals(List.of(103L, 101L, 102L), result.stream().map(DiscountShare::skuId).toList());
        assertEquals(new BigDecimal("0.01"), result.get(1).discountAmount());
        var reordered = allocator.allocate(List.of(inputs.get(1), inputs.get(2), inputs.get(0)),
                new BigDecimal("0.01"));
        assertEquals(bySku(result), bySku(reordered));
    }

    @Test
    void allocatesRemainingCentsByLargestRemainderRatherThanLargestPrice() {
        var result = allocator.allocate(List.of(base(101, "0.01"), base(102, "0.02"), base(103, "0.03")),
                new BigDecimal("0.02"));
        assertEquals(new BigDecimal("0.00"), result.get(0).discountAmount());
        assertEquals(new BigDecimal("0.01"), result.get(1).discountAmount());
        assertEquals(new BigDecimal("0.01"), result.get(2).discountAmount());
    }

    @Test
    void handlesZeroBasesZeroDiscountAndFullDiscount() {
        var bases = List.of(base(101, "0.00"), base(102, "20.00"));
        var full = allocator.allocate(bases, new BigDecimal("20.00"));
        assertEquals(new BigDecimal("0.00"), full.get(0).discountAmount());
        assertEquals(new BigDecimal("20.00"), full.get(1).discountAmount());
        assertTrue(full.stream().allMatch(line -> line.payableAmount().signum() == 0));
        var zero = allocator.allocate(List.of(base(101, "0")), BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), zero.get(0).payableAmount());
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(
                List.of(base(101, "0")), new BigDecimal("0.01")));
    }

    @Test
    void rejectsInvalidIdentityPrecisionAndExcessiveDiscount() {
        var valid = List.of(base(101, "1.00"));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(null, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(List.of(), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(valid, null));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(valid, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(valid, new BigDecimal("0.001")));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(valid, new BigDecimal("1.01")));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(
                List.of(base(101, "1"), base(101, "1")), BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(List.of(base(0, "1")), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(List.of(base(101, "0.001")), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(List.of(new DiscountBase(101, null)), BigDecimal.ZERO));
        var withNull = new ArrayList<DiscountBase>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(withNull, BigDecimal.ZERO));
    }

    @Test
    void supportsLargeProductsWithoutLongOverflowAndRejectsTotalOverflow() {
        var max = new BigDecimal("9999999999999999.99");
        var result = allocator.allocate(List.of(new DiscountBase(101, max)), max);
        assertEquals(max, result.get(0).discountAmount());
        assertEquals(new BigDecimal("0.00"), result.get(0).payableAmount());
        assertThrows(IllegalArgumentException.class, () -> allocator.allocate(
                List.of(new DiscountBase(101, max), base(102, "0.01")), BigDecimal.ONE));
    }

    @Test
    void preservesInputAndReturnsAnImmutableSnapshot() {
        var input = new ArrayList<>(List.of(base(101, "1")));
        var result = allocator.allocate(input, new BigDecimal("0.10"));
        assertEquals(new BigDecimal("1"), input.get(0).amount());
        input.clear();
        assertEquals(1, result.size());
        assertThrows(UnsupportedOperationException.class, result::clear);
    }

    @Test
    void conservesAllCentDiscountsAcrossSmallRepresentativeBaskets() {
        for (int first = 0; first <= 10; first++) {
            for (int second = 0; second <= 10; second++) {
                for (int discount = 0; discount <= first + second; discount++) {
                    var results = allocator.allocate(List.of(
                            new DiscountBase(101, BigDecimal.valueOf(first, 2)),
                            new DiscountBase(102, BigDecimal.valueOf(second, 2))),
                            BigDecimal.valueOf(discount, 2));
                    assertEquals(BigDecimal.valueOf(discount, 2), results.stream()
                            .map(DiscountShare::discountAmount).reduce(new BigDecimal("0.00"), BigDecimal::add));
                    for (var line : results) {
                        assertTrue(line.payableAmount().signum() >= 0);
                        assertEquals(line.basisAmount(), line.discountAmount().add(line.payableAmount()));
                    }
                }
            }
        }
    }

    private Map<Long, DiscountShare> bySku(List<DiscountShare> results) {
        return results.stream().collect(Collectors.toMap(DiscountShare::skuId, Function.identity()));
    }
}
