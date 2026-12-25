package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.OrderPlacementConflictException;
import com.yuan.mallportal.member.mapper.OrderBenefitMapper;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Reserves resources for a new order; payment/timeout transitions belong to R09. */
@Service
public class OrderBenefitHoldService {
    private final OrderBenefitMapper mapper;

    public OrderBenefitHoldService(OrderBenefitMapper mapper) { this.mapper = mapper; }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void hold(long memberId, long authVersion, long orderId, Long memberCouponId,
                     long points, LocalDateTime nowUtc) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("订单权益占用需要已有的可写事务");
        }
        if (memberId <= 0 || authVersion < 0 || orderId <= 0 || nowUtc == null || points < 0
                || points % 100 != 0 || (memberCouponId != null && memberCouponId <= 0)) {
            throw new IllegalArgumentException("订单权益参数无效");
        }
        if (memberCouponId != null) requireOne(mapper.holdCoupon(memberId, authVersion, orderId, memberCouponId, nowUtc));
        if (points > 0) {
            requireOne(mapper.freezePoints(memberId, authVersion, orderId, points));
            requireOne(mapper.insertPointsHold(memberId, orderId, points, nowUtc));
        }
    }

    private void requireOne(int count) {
        if (count == 0) throw new OrderPlacementConflictException();
        if (count != 1) throw new IllegalStateException("订单权益写入行数异常");
    }
}
