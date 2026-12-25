package com.yuan.mallportal.pricing;

import com.yuan.mallportal.mapper.CheckoutSkuMapper;
import com.yuan.mallportal.mapper.CheckoutPromotionMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Goods-only preview. Member checkout and application wiring are added separately. */
public class CheckoutService {
    private final CheckoutItemNormalizer normalizer;
    private final CheckoutSkuMapper skuMapper;
    private final PricingService pricingService;
    private final CheckoutPromotionMapper promotionMapper;
    private final PromotionPricingService promotionPricingService;

    public CheckoutService(CheckoutItemNormalizer normalizer, CheckoutSkuMapper skuMapper,
                           PricingService pricingService, CheckoutPromotionMapper promotionMapper,
                           PromotionPricingService promotionPricingService) {
        this.normalizer = normalizer;
        this.skuMapper = skuMapper;
        this.pricingService = pricingService;
        this.promotionMapper = promotionMapper;
        this.promotionPricingService = promotionPricingService;
    }

    public PricingResult previewGoods(List<SkuSelection> selections) {
        return pricingService.calculate(loadInputs(selections));
    }

    public PromotionPreviewResult previewPromotions(List<SkuSelection> selections) {
        List<SkuPriceInput> inputs = loadInputs(selections);
        PricingResult original = pricingService.calculate(inputs);
        List<Long> skuIds = inputs.stream().map(SkuPriceInput::skuId).toList();
        List<SkuPromotion> promotions = promotionMapper.selectActiveBySkuIds(skuIds);
        if (promotions == null) {
            throw new IllegalStateException("促销查询返回无效结果");
        }
        Map<Long, Map<PromotionType, SkuPromotion>> rules = new HashMap<>();
        for (SkuPromotion promotion : promotions) {
            if (promotion == null || promotion.promotionId() <= 0 || !skuIds.contains(promotion.skuId())) {
                throw new IllegalStateException("促销查询结果异常");
            }
            if (promotion.promotionType() == null) {
                throw new IllegalStateException("服务器促销类型缺失");
            }
            var byType = rules.computeIfAbsent(promotion.skuId(),
                    ignored -> new EnumMap<>(PromotionType.class));
            if (byType.putIfAbsent(promotion.promotionType(), promotion) != null) {
                throw new IllegalStateException("同一SKU同一类型返回多条活动");
            }
        }
        List<PromotionResult> lines = new ArrayList<>();
        BigDecimal discount = new BigDecimal("0.00");
        BigDecimal payable = new BigDecimal("0.00");
        for (PricedOrderLine line : original.lines()) {
            PromotionResult result = calculatePromotion(line, rules.getOrDefault(line.skuId(), Map.of()));
            lines.add(result);
            discount = discount.add(result.promotionAmount());
            payable = payable.add(result.payableAmount());
        }
        if (original.goodsAmount().compareTo(discount.add(payable)) != 0) {
            throw new IllegalStateException("促销金额汇总不一致");
        }
        return new PromotionPreviewResult(lines, original.goodsAmount(), discount, payable);
    }

    private PromotionResult calculatePromotion(PricedOrderLine line,
                                               Map<PromotionType, SkuPromotion> promotions) {
        var input = new SkuPriceInput(line.skuId(), line.unitPrice(), line.quantity());
        TierPromotionRule tier = null;
        FullReductionRule full = null;
        try {
            for (SkuPromotion promotion : promotions.values()) {
                switch (promotion.promotionType()) {
                case TIER_DISCOUNT -> {
                    if (promotion.minQuantity() == null || promotion.discountRate() == null
                            || promotion.thresholdAmount() != null || promotion.reductionAmount() != null) {
                        throw new IllegalArgumentException("件数折扣字段组合错误");
                    }
                    tier = new TierPromotionRule(promotion.minQuantity(), promotion.discountRate());
                }
                case FULL_REDUCTION -> {
                    if (promotion.minQuantity() != null || promotion.discountRate() != null
                            || promotion.thresholdAmount() == null || promotion.reductionAmount() == null) {
                        throw new IllegalArgumentException("金额满减字段组合错误");
                    }
                    full = new FullReductionRule(promotion.thresholdAmount(), promotion.reductionAmount());
                }
                }
            }
            return promotionPricingService.calculateStacked(input, tier, full);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("服务器促销规则无效", ex);
        }
    }

    private List<SkuPriceInput> loadInputs(List<SkuSelection> selections) {
        List<SkuSelection> normalized = normalizer.normalize(selections);
        List<Long> skuIds = normalized.stream().map(SkuSelection::skuId).toList();
        List<SkuQuote> quotes = skuMapper.selectSellableByIds(skuIds);
        if (quotes == null) {
            throw new IllegalStateException("SKU查询返回无效结果");
        }
        Map<Long, SkuQuote> byId = new HashMap<>();
        for (SkuQuote quote : quotes) {
            if (quote == null || quote.skuId() <= 0 || quote.availableStock() < 0
                    || byId.putIfAbsent(quote.skuId(), quote) != null) {
                throw new IllegalStateException("SKU查询结果异常");
            }
        }
        List<SkuPriceInput> inputs = new ArrayList<>();
        for (SkuSelection selection : normalized) {
            SkuQuote quote = byId.get(selection.skuId());
            if (quote == null) {
                throw new IllegalArgumentException("SKU不存在或不可购买：" + selection.skuId());
            }
            if (selection.quantity() > quote.availableStock()) {
                throw new IllegalArgumentException("SKU可用库存不足：" + selection.skuId());
            }
            inputs.add(new SkuPriceInput(selection.skuId(), quote.unitPrice(), selection.quantity()));
        }
        return List.copyOf(inputs);
    }
}
