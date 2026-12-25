package com.yuan.mallportal.member.model;
import com.yuan.mallportal.pricing.CheckoutQuote;
import java.util.List;
import java.util.Objects;
/** Preview only, without a persisted order or stock reservation. */
public record ConfirmOrderView(CheckoutQuote quote, List<MemberReceiveAddress> addresses, CouponCandidatePage couponCandidates) {
    public ConfirmOrderView {
        Objects.requireNonNull(quote);
        Objects.requireNonNull(couponCandidates);
        addresses = List.copyOf(addresses);
    }
}
