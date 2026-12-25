package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.OrderStockUnavailableException;
import com.yuan.mallportal.member.mapper.OrderStockMapper;
import com.yuan.mallportal.pricing.CheckoutItemNormalizer;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Internal component: must join the future complete order transaction, never commit stock alone. */
@Service
public class OrderStockReservationService {
    private final CheckoutItemNormalizer normalizer;
    private final OrderStockMapper mapper;

    public OrderStockReservationService(CheckoutItemNormalizer normalizer, OrderStockMapper mapper) {
        this.normalizer = normalizer;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reserve(List<SkuSelection> selections) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("库存预占需要已有的可写事务");
        }
        var ordered = normalizer.normalize(selections).stream()
                .sorted(Comparator.comparingLong(SkuSelection::skuId)).toList();
        for (var selection : ordered) {
            int changed = mapper.reserveSellable(selection.skuId(), selection.quantity());
            if (changed == 0) throw new OrderStockUnavailableException();
            if (changed != 1) throw new IllegalStateException("库存预占影响行数异常");
        }
    }
}
