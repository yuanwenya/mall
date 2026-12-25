package com.yuan.mallauth.dto;

import java.util.List;

/** Auth constructs this request from a server-side session, never from a public identity field. */
public record MemberInternalCheckoutCommand(MemberPrincipal identity, List<MemberCheckoutCommand.Item> items,
                                            Long requestedPoints) { }
