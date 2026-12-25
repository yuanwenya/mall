package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;

/** Internal cart quote: selected items are loaded by the server. */
public record MemberCartCheckoutCommand(MemberIdentity identity, Long requestedPoints) { }
