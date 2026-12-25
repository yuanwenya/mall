package com.yuan.mallportal.member.service;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.pricing.*;
import java.math.*;
import java.util.*;
import java.util.function.ToLongFunction;

/** Internal pure assembly. No writes, inventory reservation or public client input. */
public class OrderSnapshotAssembler {
    public OrderSnapshot assemble(CheckoutQuote quote, List<OrderSkuSnapshot> metadata) {
        if (quote == null || quote.promotion() == null || quote.coupon() == null
                || quote.integration() == null || quote.amount() == null) throw invalid();
        var p = quote.promotion(); var c = quote.coupon(); var i = quote.integration();
        var promotions = index(p.lines(), PromotionResult::skuId);
        var coupons = index(c.lines(), CouponCheckoutLine::skuId);
        var points = index(i.shares(), DiscountShare::skuId);
        var skus = index(metadata, OrderSkuSnapshot::skuId);
        if (!promotions.keySet().equals(coupons.keySet()) || !promotions.keySet().equals(points.keySet())
                || !promotions.keySet().equals(skus.keySet()) || i.usedPoints() < 0) throw invalid();
        var items = new ArrayList<OrderItemDraft>();
        BigDecimal total=BigDecimal.ZERO, promo=BigDecimal.ZERO, coupon=BigDecimal.ZERO,
                integration=BigDecimal.ZERO, paid=BigDecimal.ZERO;
        for (var line : p.lines()) {
            var sku=skus.get(line.skuId()); var cl=coupons.get(line.skuId()); var share=points.get(line.skuId());
            if (sku.productId() <= 0 || blank(sku.productName()) || blank(sku.skuCode()) || blank(sku.specJson())
                    || line.quantity() < 1 || line.quantity() > 999) throw invalid();
            var unit=money(line.originalUnitPrice()); same(unit,sku.unitPrice());
            var original=money(line.originalAmount()); same(original,unit.multiply(BigDecimal.valueOf(line.quantity())));
            var promotion=money(line.promotionAmount()); var afterPromotion=money(line.payableAmount());
            same(original,promotion.add(afterPromotion)); same(afterPromotion,cl.promotionPayableAmount());
            var cd=money(cl.couponAmount()); var afterCoupon=money(cl.payableAmount());
            same(afterPromotion,cd.add(afterCoupon)); same(afterCoupon,share.basisAmount());
            var pd=money(share.discountAmount()); var pay=money(share.payableAmount());
            same(afterCoupon,pd.add(pay));
            items.add(new OrderItemDraft(sku.productId(),sku.skuId(),sku.productName(),sku.skuCode(),sku.specJson(),
                    unit,line.quantity(),original,promotion,cd,pd,pay));
            total=total.add(original); promo=promo.add(promotion); coupon=coupon.add(cd);
            integration=integration.add(pd); paid=paid.add(pay);
        }
        same(total,p.originalAmount()); same(promo,p.promotionAmount());
        same(total.subtract(promo),p.payableAmount()); same(p.payableAmount(),c.promotionPayableAmount());
        same(coupon,c.couponAmount()); same(total.subtract(promo).subtract(coupon),c.payableAmount());
        same(c.payableAmount(),i.couponPayableAmount()); same(integration,i.integrationAmount()); same(paid,i.payableAmount());
        if (!i.equals(quote.amount().goods())) throw invalid();
        var freight=money(quote.amount().freightAmount()); var payable=money(quote.amount().payableAmount());
        same(paid.add(freight),payable);
        return new OrderSnapshot(items,money(total),money(promo),money(coupon),money(integration),freight,payable,i.usedPoints());
    }
    private <T> Map<Long,T> index(List<T> rows, ToLongFunction<T> key) {
        if (rows == null || rows.isEmpty() || rows.size() > 100) throw invalid();
        var map=new LinkedHashMap<Long,T>();
        for (T row:rows) {
            if (row == null) throw invalid(); long id=key.applyAsLong(row);
            if (id <= 0 || map.putIfAbsent(id,row) != null) throw invalid();
        }
        return map;
    }
    private BigDecimal money(BigDecimal value) {
        if (value == null || value.signum() < 0) throw invalid();
        try {
            var normalized=value.setScale(2,RoundingMode.UNNECESSARY);
            if (normalized.precision() > 18) throw invalid();
            return normalized;
        } catch (ArithmeticException ex) { throw new IllegalStateException("订单金额精度无效",ex); }
    }
    private void same(BigDecimal a, BigDecimal b) { if (money(a).compareTo(money(b)) != 0) throw invalid(); }
    private boolean blank(String text) { return text == null || text.isBlank(); }
    private IllegalStateException invalid() { return new IllegalStateException("订单快照数据或金额不一致"); }
}
