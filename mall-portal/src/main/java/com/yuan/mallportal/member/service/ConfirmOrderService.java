package com.yuan.mallportal.member.service;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.web.ConfirmOrderCommand;
import org.springframework.stereotype.Service;
@Service
public class ConfirmOrderService {
    private final MemberCheckoutService checkout;
    private final MemberAddressService addresses;
    private final CouponCandidateService candidates;
    public ConfirmOrderService(MemberCheckoutService checkout, MemberAddressService addresses, CouponCandidateService candidates) {
        this.checkout = checkout;
        this.addresses = addresses;
        this.candidates = candidates;
    }
    public ConfirmOrderView confirm(MemberIdentity identity, ConfirmOrderCommand command) {
        if (command == null) throw new IllegalArgumentException("确认单参数不能为空");
        var quote = command.memberCouponId() == null
                ? checkout.quoteCartWithoutCoupon(identity, command.requestedPoints())
                : checkout.quoteCartWithCoupon(identity, command.requestedPoints(), command.memberCouponId());
        var eligible = candidates.list(identity, quote.promotion().lines(), command.couponPageNum(), command.couponPageSize());
        return new ConfirmOrderView(quote, addresses.list(identity), eligible);
    }
}
