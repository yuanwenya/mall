package com.yuan.mallportal.member.model;
import java.math.BigDecimal;
import java.time.LocalDateTime;
/** Internal transaction input, never a public price/identity request body. */
public record OrderDraft(long memberId, String orderSn, String requestKey, String requestHash,
                         MemberReceiveAddress receiver, Long memberCouponId, long usedPoints,
                         BigDecimal totalAmount, BigDecimal promotionAmount, BigDecimal couponAmount,
                         BigDecimal integrationAmount, BigDecimal freightAmount, BigDecimal payAmount,
                         LocalDateTime expireAt) { }
