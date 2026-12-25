package com.yuan.malladmin.export;
import java.math.BigDecimal;
public record ExportRow(long id, String name, long categoryId, Long brandId,
        BigDecimal minPrice, int publishStatus, long version) {
}
