package com.yuan.mallportal.member.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Internal persisted result for request-key replay; requestHash is not a public response field. */
public record PlacedOrderRow(long id, long memberId, String orderSn, String requestHash,
                             int status, BigDecimal payAmount, LocalDateTime expireAt) { }
