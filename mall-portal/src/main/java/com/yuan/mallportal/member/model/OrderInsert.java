package com.yuan.mallportal.member.model;
/** Mutable key receiver for MyBatis generated keys; the draft remains immutable. */
public class OrderInsert {
    private Long id;
    private final OrderDraft draft;
    public OrderInsert(OrderDraft draft) { this.draft = java.util.Objects.requireNonNull(draft); }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public OrderDraft getDraft() { return draft; }
}
