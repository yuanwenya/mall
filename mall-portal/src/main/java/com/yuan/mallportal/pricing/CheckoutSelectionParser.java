package com.yuan.mallportal.pricing;

import java.util.ArrayList;
import java.util.List;

public class CheckoutSelectionParser {
    public List<SkuSelection> parse(String text) {
        if (text == null || text.isBlank() || text.length() > 4096) {
            throw new IllegalArgumentException("请提供checkout.items，例如101:1,102:2");
        }
        String[] items = text.split(",", -1);
        if (items.length > 100) {
            throw new IllegalArgumentException("结算选择不能超过100条");
        }
        List<SkuSelection> selections = new ArrayList<>();
        for (String item : items) {
            String[] pair = item.trim().split(":", -1);
            if (pair.length != 2) {
                throw new IllegalArgumentException("每项必须使用SKU编号:数量格式");
            }
            final long skuId;
            final int quantity;
            try {
                skuId = Long.parseLong(pair[0].trim());
                quantity = Integer.parseInt(pair[1].trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("SKU编号和数量必须是范围内的整数");
            }
            if (skuId <= 0 || quantity < 1 || quantity > 999) {
                throw new IllegalArgumentException("SKU编号必须大于0，数量必须在1到999之间");
            }
            selections.add(new SkuSelection(skuId, quantity));
        }
        return List.copyOf(selections);
    }
}
