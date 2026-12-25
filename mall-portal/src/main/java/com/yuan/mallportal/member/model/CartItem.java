package com.yuan.mallportal.member.model;

/** Cart preference only; prices and stock are read again for each quote. */
public record CartItem(long id, long memberId, long skuId, int quantity, int checked, long version) { }
