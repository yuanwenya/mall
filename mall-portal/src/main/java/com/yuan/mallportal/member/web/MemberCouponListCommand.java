package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;

/** Internal query; the caller supplies session-derived identity. */
public record MemberCouponListCommand(MemberIdentity identity, Integer pageNum, Integer pageSize) { }
