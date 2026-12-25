package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.MemberIdentity;

/** Internal identity is supplied by the authenticated caller, not a public client. */
public record CartQuantityCommand(MemberIdentity identity, Integer quantity, Long version) { }
