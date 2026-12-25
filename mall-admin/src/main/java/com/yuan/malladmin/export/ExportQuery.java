package com.yuan.malladmin.export;

import com.yuan.malladmin.exception.InvalidRequestException;
import java.math.BigDecimal;

/** Immutable filter snapshot. Pagination belongs to the worker, not the request. */
public record ExportQuery(String keyword, BigDecimal minPrice, BigDecimal maxPrice) {
    public ExportQuery {
        keyword = keyword == null ? "" : keyword.trim();
        if (keyword.length() > 100) throw new InvalidRequestException("关键词不能超过100字符");
        for (BigDecimal value : new BigDecimal[]{minPrice, maxPrice}) {
            if (value != null && (value.signum() < 0 || value.scale() > 2 || value.precision() > 18)) {
                throw new InvalidRequestException("价格必须非负且最多2位小数、16位整数");
            }
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new InvalidRequestException("最低价格不能超过最高价格");
        }
    }
}
