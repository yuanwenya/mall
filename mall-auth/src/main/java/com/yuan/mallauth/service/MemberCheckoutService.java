package com.yuan.mallauth.service;

import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.client.MemberCheckoutClient;
import com.yuan.mallauth.client.MemberCouponCheckoutClient;
import com.yuan.mallauth.client.MemberCartCheckoutClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.AuthUnavailableException;
import com.yuan.mallauth.exception.CheckoutRejectedException;
import feign.FeignException;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

@Service
public class MemberCheckoutService {
    private final MemberSessionGateway sessions;
    private final MemberCheckoutClient client;
    private final MemberCouponCheckoutClient couponClient;
    private final MemberCartCheckoutClient cartClient;

    public MemberCheckoutService(MemberSessionGateway sessions, MemberCheckoutClient client,
                                  MemberCouponCheckoutClient couponClient, MemberCartCheckoutClient cartClient) {
        this.sessions = sessions;
        this.client = client;
        this.couponClient = couponClient;
        this.cartClient = cartClient;
    }

    public MemberCheckoutQuoteView quoteWithoutCoupon(MemberCheckoutCommand command) {
        return quote(command, null);
    }

    public MemberCheckoutQuoteView quoteWithCoupon(MemberCouponCheckoutCommand command) {
        if (command == null || command.memberCouponId() == null || command.memberCouponId() <= 0) {
            throw new CheckoutRejectedException();
        }
        return quote(new MemberCheckoutCommand(command.items(), command.requestedPoints()), command.memberCouponId());
    }

    private MemberCheckoutQuoteView quote(MemberCheckoutCommand command, Long memberCouponId) {
        var identity = currentMember();
        requireValid(command);
        var items = List.copyOf(command.items());
        return execute(() -> memberCouponId == null
                ? client.quoteWithoutCoupon(new MemberInternalCheckoutCommand(identity, items, command.requestedPoints()))
                : couponClient.quoteWithCoupon(new MemberInternalCouponCheckoutCommand(identity, items,
                        command.requestedPoints(), memberCouponId)), memberCouponId != null);
    }

    public MemberCheckoutQuoteView quoteCartWithoutCoupon(MemberCartCheckoutCommand command) {
        if (command == null) throw new CheckoutRejectedException();
        return quoteCart(command.requestedPoints(), null);
    }

    public MemberCheckoutQuoteView quoteCartWithCoupon(MemberCartCouponCheckoutCommand command) {
        if (command == null || command.memberCouponId() == null || command.memberCouponId() <= 0) {
            throw new CheckoutRejectedException();
        }
        return quoteCart(command.requestedPoints(), command.memberCouponId());
    }

    private MemberCheckoutQuoteView quoteCart(Long requestedPoints, Long memberCouponId) {
        var identity = currentMember();
        if (requestedPoints == null || requestedPoints < 0) throw new CheckoutRejectedException();
        return execute(() -> memberCouponId == null
                ? cartClient.quoteWithoutCoupon(new MemberInternalCartCheckoutCommand(identity, requestedPoints))
                : cartClient.quoteWithCoupon(new MemberInternalCartCouponCheckoutCommand(identity, requestedPoints, memberCouponId)),
                memberCouponId != null);
    }

    private MemberPrincipal currentMember() {
        var identity = sessions.currentSnapshot();
        if (identity == null || identity.id() == null || identity.id() <= 0 || !"member".equals(identity.loginType())
                || identity.authVersion() == null || identity.authVersion() < 0) throw expired();
        return identity;
    }

    private MemberCheckoutQuoteView execute(Supplier<ApiResponse<MemberCheckoutQuoteView>> request, boolean expectedCoupon) {
        ApiResponse<MemberCheckoutQuoteView> response;
        try {
            response = request.get();
        } catch (FeignException ex) {
            if (ex.status() == 401) throw expired();
            if (ex.status() == 400) throw new CheckoutRejectedException();
            throw new AuthUnavailableException();
        }
        if (response != null && response.getCode() == 401) throw expired();
        if (response != null && response.getCode() == 400) throw new CheckoutRejectedException();
        var quote = response == null ? null : response.getData();
        if (response == null || response.getCode() != 200 || quote == null
                || !Boolean.valueOf(expectedCoupon).equals(quote.couponSelected()) || quote.promotion() == null
                || quote.coupon() == null || quote.integration() == null || quote.amount() == null
                || quote.amount().payableAmount() == null || quote.amount().payableAmount().signum() < 0) {
            throw new AuthUnavailableException();
        }
        return quote;
    }

    private void requireValid(MemberCheckoutCommand command) {
        if (command == null || command.items() == null || command.items().isEmpty() || command.items().size() > 100
                || command.requestedPoints() == null || command.requestedPoints() < 0) throw new CheckoutRejectedException();
        for (var item : command.items()) {
            if (item == null || item.skuId() == null || item.skuId() <= 0 || item.quantity() == null
                    || item.quantity() < 1 || item.quantity() > 999) throw new CheckoutRejectedException();
        }
    }

    private NotLoginException expired() {
        return NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN, "会员身份已失效，请重新登录", null);
    }
}
