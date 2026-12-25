package com.yuan.mallportal.pricing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CheckoutItemNormalizer {
    public List<SkuSelection> normalize(List<SkuSelection> selections) {
        if (selections == null || selections.isEmpty() || selections.size() > 100) {
            throw new IllegalArgumentException("结算选择必须在1到100条之间");
        }
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (SkuSelection selection : selections) {
            if (selection == null || selection.skuId() <= 0) {
                throw new IllegalArgumentException("SKU不能为空且id必须大于0");
            }
            if (selection.quantity() < 1 || selection.quantity() > 999) {
                throw new IllegalArgumentException("每次选择数量必须在1到999之间");
            }
            int merged = quantities.getOrDefault(selection.skuId(), 0) + selection.quantity();
            if (merged > 999) {
                throw new IllegalArgumentException("同一SKU合并后的数量不能超过999");
            }
            quantities.put(selection.skuId(), merged);
        }
        List<SkuSelection> normalized = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            normalized.add(new SkuSelection(entry.getKey(), entry.getValue()));
        }
        return List.copyOf(normalized);
    }
}
