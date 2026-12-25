package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.List;

/** Internal transport: identity must be supplied by the authenticated service caller. */
public record MemberCheckoutCommand(MemberIdentity identity, List<SkuSelection> items,
                                    Long requestedPoints) { }
