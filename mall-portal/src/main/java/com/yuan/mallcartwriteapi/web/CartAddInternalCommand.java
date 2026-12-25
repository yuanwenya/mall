package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.MemberIdentity;

/** Internal transport only: identity is supplied by a trusted authenticated caller. */
public record CartAddInternalCommand(MemberIdentity identity, Long skuId, Integer quantity) { }
