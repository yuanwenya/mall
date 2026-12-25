package com.yuan.mallportal.member.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DATETIME fields are stored as UTC wall time by contract, converted explicitly by the reader. */
public record CouponTemplateRow(long id, String scopeType, BigDecimal minimumAmount,
                                 BigDecimal discountAmount, int enabled,
                                 LocalDateTime startsAtUtc, LocalDateTime expiresAtUtc) { }
