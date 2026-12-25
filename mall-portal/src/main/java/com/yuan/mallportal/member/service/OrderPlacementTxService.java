package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.web.OrderPlacementCommand;
import com.yuan.mallportal.pricing.SkuSelection;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.*;

public class OrderPlacementTxService {
    private final OrderPlacementMapper placement;
    private final OrderWriteMapper writes;
    private final OrderSnapshotMapper metadata;
    private final MemberCheckoutService checkout;
    private final MemberAddressService addresses;
    private final OrderSnapshotAssembler assembler;
    private final OrderStockReservationService stock;
    private final OrderBenefitHoldService benefits;
    private final Clock clock;

    public OrderPlacementTxService(OrderPlacementMapper placement, OrderWriteMapper writes, OrderSnapshotMapper metadata,
            MemberCheckoutService checkout, MemberAddressService addresses, OrderSnapshotAssembler assembler,
            OrderStockReservationService stock, OrderBenefitHoldService benefits, Clock clock) {
        this.placement=placement; this.writes=writes; this.metadata=metadata; this.checkout=checkout;
        this.addresses=addresses; this.assembler=assembler; this.stock=stock; this.benefits=benefits; this.clock=clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OrderPlacementView place(MemberIdentity identity, OrderPlacementCommand command, String hash) {
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0 || !"member".equals(identity.loginType()))
            throw new MemberAccessRejectedException();
        if (command == null || hash == null || !hash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("订单参数无效");
        Long locked = placement.lockMember(identity.id(), identity.authVersion());
        if (locked == null) throw new MemberAccessRejectedException();
        if (locked.longValue() != identity.id()) throw new IllegalStateException("会员锁异常");
        var existing = placement.findByKey(identity.id(), command.requestKey());
        if (existing != null) return matchExisting(existing, identity.id(), hash);

        var cart = placement.lockCheckedCart(identity.id());
        if (cart == null) throw new IllegalStateException("购物车结果异常");
        if (cart.isEmpty() || cart.size() > 100) throw new IllegalArgumentException("请勾选1至100种SKU");
        var selections = new ArrayList<SkuSelection>(); var seen = new HashSet<Long>();
        for (var row : cart) {
            if (row == null || row.id() <= 0 || row.memberId() != identity.id() || row.checked() != 1
                    || row.skuId() <= 0 || row.quantity() < 1 || row.quantity() > 999 || row.version() < 0 || !seen.add(row.skuId()))
                throw new IllegalStateException("购物车记录异常");
            selections.add(new SkuSelection(row.skuId(), row.quantity()));
        }
        var receiver = addresses.getItem(identity, command.addressId());
        var skuIds = seen.stream().sorted().toList();
        var skuRows = metadata.lockSellable(skuIds);
        var quote = command.memberCouponId() == null
                ? checkout.quoteWithoutCoupon(identity, selections, command.requestedPoints())
                : checkout.quoteWithCoupon(identity, selections, command.requestedPoints(), command.memberCouponId());
        var snapshot = assembler.assemble(quote, skuRows);
        var now = nowUtc(); var expires = now.plusMinutes(30);
        String orderSn = UUID.randomUUID().toString().replace("-", "");
        var draft = new OrderDraft(identity.id(), orderSn, command.requestKey(), hash, receiver, command.memberCouponId(),
                snapshot.usedPoints(), snapshot.totalAmount(), snapshot.promotionAmount(), snapshot.couponAmount(),
                snapshot.integrationAmount(), snapshot.freightAmount(), snapshot.payAmount(), expires);
        var row = new OrderInsert(draft);
        if (writes.insertOrder(row) != 1 || row.getId() == null || row.getId() <= 0) throw new IllegalStateException("订单头写入失败");
        stock.reserve(selections);
        if (writes.insertItems(row.getId(), snapshot.items()) != snapshot.items().size()) throw new IllegalStateException("订单项写入失败");
        benefits.hold(identity.id(), identity.authVersion(), row.getId(), command.memberCouponId(), snapshot.usedPoints(), nowUtc());
        for (var item : cart) {
            if (placement.deleteCartRow(identity.id(), item.id(), item.version()) != 1) throw new OrderPlacementConflictException();
        }
        if (!nowUtc().isBefore(expires)) throw new OrderPlacementConflictException();
        if (placement.insertTimeout(row.getId(), UUID.randomUUID().toString(), nowUtc()) != 1)
            throw new IllegalStateException("订单超时事件写入失败");
        return new OrderPlacementView(row.getId(), orderSn, 0, snapshot.payAmount(), expires);
    }

    public static OrderPlacementView matchExisting(PlacedOrderRow row, long memberId, String hash) {
        if (row.memberId() != memberId || !hash.equals(row.requestHash())) throw new OrderPlacementConflictException();
        return OrderPlacementView.from(row);
    }
    private LocalDateTime nowUtc() { return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS); }
}
