package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CartItem;
import com.yuan.mallportal.member.model.PlacedOrderRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/** Coordinates persisted order replay, cart consumption and Outbox within the order transaction. */
public interface OrderPlacementMapper {
    Long lockMember(@Param("memberId") long memberId, @Param("authVersion") long authVersion);

    PlacedOrderRow findByKey(@Param("memberId") long memberId, @Param("requestKey") String requestKey);

    List<CartItem> lockCheckedCart(@Param("memberId") long memberId);

    int deleteCartRow(@Param("memberId") long memberId, @Param("id") long id, @Param("version") long version);

    int insertTimeout(@Param("orderId") long orderId, @Param("eventId") String eventId,
                      @Param("nowUtc") LocalDateTime nowUtc);
}
