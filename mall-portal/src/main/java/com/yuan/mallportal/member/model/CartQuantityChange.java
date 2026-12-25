package com.yuan.mallportal.member.model;

/** Accepted quantity and new cart version; not a reservation or a future-state guarantee. */
public record CartQuantityChange(long cartItemId, int quantity, long version) { }
