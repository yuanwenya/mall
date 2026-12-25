package com.yuan.mallportal.member.mapper;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Param;

/** All writes participate in the same transaction as the newly inserted order. */
public interface OrderBenefitMapper {
    int holdCoupon(@Param("memberId") long memberId, @Param("authVersion") long authVersion,
                   @Param("orderId") long orderId, @Param("memberCouponId") long memberCouponId,
                   @Param("nowUtc") LocalDateTime nowUtc);

    int freezePoints(@Param("memberId") long memberId, @Param("authVersion") long authVersion,
                     @Param("orderId") long orderId, @Param("points") long points);

    int insertPointsHold(@Param("memberId") long memberId, @Param("orderId") long orderId,
                         @Param("points") long points, @Param("nowUtc") LocalDateTime nowUtc);
}
