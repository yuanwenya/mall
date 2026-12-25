package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.pricing.CheckoutQuote;
import com.yuan.mallportal.pricing.CheckoutQuoteFacade;
import com.yuan.mallportal.pricing.SkuSelection;
import java.util.List;
import org.springframework.stereotype.Service;

/** Read-only preview: no stock lock, points debit, coupon use or order creation. */
@Service
public class MemberCheckoutService {
    private final MemberAccountService accounts;
    private final CheckoutQuoteFacade quotes;
    private final MemberCouponReadService coupons;
    private final CartSelectionService cartSelections;

    public MemberCheckoutService(MemberAccountService accounts, CheckoutQuoteFacade quotes,
                                  MemberCouponReadService coupons, CartSelectionService cartSelections) {
        this.accounts = accounts;
        this.quotes = quotes;
        this.coupons = coupons;
        this.cartSelections = cartSelections;
    }

    public CheckoutQuote quoteWithoutCoupon(MemberIdentity identity, List<SkuSelection> items,
                                            Long requestedPoints) {
        if (requestedPoints == null || requestedPoints < 0) {
            throw new IllegalArgumentException("请提供非负的使用积分数量");
        }
        var account = accounts.requireActiveAccount(identity);
        return quotes.quoteWithoutCoupon(items, account.id(), account.integrationPoints(), requestedPoints);
    }

    public CheckoutQuote quoteWithCoupon(MemberIdentity identity, List<SkuSelection> items,
                                         Long requestedPoints, Long memberCouponId) {
        if (requestedPoints == null || requestedPoints < 0 || memberCouponId == null || memberCouponId <= 0) {
            throw new IllegalArgumentException("请提供有效的领券记录ID与非负的使用积分数量");
        }
        var account = accounts.requireActiveAccount(identity);
        var loaded = coupons.loadOwnedAvailable(memberCouponId, account.id());
        return quotes.quoteWithCoupon(items, loaded.memberCoupon(), account.id(), loaded.definition(),
                account.integrationPoints(), requestedPoints);
    }

    public CheckoutQuote quoteCartWithoutCoupon(MemberIdentity identity, Long requestedPoints) {
        if (requestedPoints == null || requestedPoints < 0) {
            throw new IllegalArgumentException("请提供非负的使用积分数量");
        }
        var cart = cartSelections.loadSnapshot(identity);
        return quotes.quoteWithoutCoupon(cart.items(), cart.account().id(), cart.account().integrationPoints(), requestedPoints);
    }

    public CheckoutQuote quoteCartWithCoupon(MemberIdentity identity, Long requestedPoints, Long memberCouponId) {
        if (requestedPoints == null || requestedPoints < 0 || memberCouponId == null || memberCouponId <= 0) {
            throw new IllegalArgumentException("请提供有效的领券记录ID与非负的使用积分数量");
        }
        var cart = cartSelections.loadSnapshot(identity);
        var loaded = coupons.loadOwnedAvailable(memberCouponId, cart.account().id());
        return quotes.quoteWithCoupon(cart.items(), loaded.memberCoupon(), cart.account().id(), loaded.definition(),
                cart.account().integrationPoints(), requestedPoints);
    }
}
