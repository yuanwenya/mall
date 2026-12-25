package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.List;

/** Internal request: select a claimed coupon, never supply its amount or rules. */
public record MemberCouponCheckoutCommand(MemberIdentity identity, List<SkuSelection> items,
                                          Long requestedPoints, Long memberCouponId) { }
