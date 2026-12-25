package com.yuan.mallportal.lifecycle;
import org.apache.ibatis.annotations.Param;
public interface OrderLifecycleMapper {
 OrderState findById(@Param("id") long id);
 OrderState findBySn(@Param("sn") String sn);
 Long lockMember(@Param("memberId") long memberId);
 OrderState lockOrder(@Param("id") long id);
 java.util.List<StockLine> items(@Param("id") long id);
 int markPaid(@Param("id") long id, @Param("paymentId") String paymentId, @Param("now") java.time.LocalDateTime now);
 int markCancelled(@Param("id") long id, @Param("now") java.time.LocalDateTime now);
 int consumeStock(@Param("skuId") long skuId, @Param("quantity") int quantity);
 int releaseStock(@Param("skuId") long skuId, @Param("quantity") int quantity);
 int useCoupon(@Param("id") long id, @Param("memberId") long memberId, @Param("couponId") long couponId);
 int releaseCoupon(@Param("id") long id, @Param("memberId") long memberId, @Param("couponId") long couponId);
 int settlePoints(@Param("id") long id, @Param("memberId") long memberId, @Param("points") long points, @Param("state") String state);
 int deductPoints(@Param("memberId") long memberId, @Param("points") long points);
 int unfreezePoints(@Param("memberId") long memberId, @Param("points") long points);
 PaymentRecord paymentByEvent(@Param("eventId") String eventId);
 PaymentRecord paymentById(@Param("paymentId") String paymentId);
 int insertPayment(@Param("fact") PaymentFact fact, @Param("id") long id, @Param("hash") String hash, @Param("outcome") String outcome, @Param("now") java.time.LocalDateTime now);
 int insertRefund(@Param("id") long id, @Param("paymentId") String paymentId, @Param("amount") java.math.BigDecimal amount, @Param("now") java.time.LocalDateTime now);
 int appendEvent(@Param("id") long id, @Param("eventId") String eventId, @Param("type") String type, @Param("now") java.time.LocalDateTime now);
 long maxOrderId();
 java.util.List<ExpiredOrderCandidate> expiredPage(@Param("cutoff") java.time.LocalDateTime cutoff,
  @Param("upper") long upper, @Param("afterExpiry") java.time.LocalDateTime afterExpiry,
  @Param("afterId") long afterId, @Param("limit") int limit);
 boolean hasExpiredAfter(@Param("cutoff") java.time.LocalDateTime cutoff,
  @Param("upper") long upper, @Param("afterExpiry") java.time.LocalDateTime afterExpiry, @Param("afterId") long afterId);
 RefundTask dueRefund(@Param("now") java.time.LocalDateTime now);
 int claimRefund(@Param("id") long id, @Param("token") String token, @Param("now") java.time.LocalDateTime now, @Param("lease") java.time.LocalDateTime lease);
 int finishRefund(@Param("id") long id, @Param("token") String token, @Param("state") String state, @Param("next") java.time.LocalDateTime next, @Param("error") String error);
 int deadRefund(@Param("id") long id);
}
