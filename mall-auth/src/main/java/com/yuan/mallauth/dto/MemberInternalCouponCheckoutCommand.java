package com.yuan.mallauth.dto;

import java.util.List;

/** Identity comes from the member session; portal reloads ownership, rules and balance. */
public record MemberInternalCouponCheckoutCommand(MemberPrincipal identity,
        List<MemberCheckoutCommand.Item> items, Long requestedPoints, Long memberCouponId) { }
