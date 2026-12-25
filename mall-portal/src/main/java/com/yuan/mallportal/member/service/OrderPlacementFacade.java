package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.*;
import com.yuan.mallportal.member.mapper.OrderPlacementMapper;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.web.OrderPlacementCommand;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import org.springframework.dao.*;

public class OrderPlacementFacade {
    private final OrderPlacementTxService transaction;
    private final OrderPlacementMapper mapper;
    private final MemberAccountService accounts;
    public OrderPlacementFacade(OrderPlacementTxService transaction, OrderPlacementMapper mapper, MemberAccountService accounts) {
        this.transaction=transaction; this.mapper=mapper; this.accounts=accounts;
    }
    public OrderPlacementView place(MemberIdentity identity, OrderPlacementCommand command) {
        if (identity == null || command == null) throw new IllegalArgumentException("订单参数不能为空");
        String hash = requestHash(identity.id(), command);
        try {
            return transaction.place(identity, command, hash);
        } catch (DuplicateKeyException conflict) {
            // This catch is outside the failed transaction proxy. Never continue writes in a rollback-only transaction.
            accounts.requireActiveAccount(identity);
            var existing = mapper.findByKey(identity.id(), command.requestKey());
            if (existing == null) throw new OrderPlacementConflictException(conflict);
            return OrderPlacementTxService.matchExisting(existing, identity.id(), hash);
        } catch (ConcurrencyFailureException conflict) {
            throw new OrderPlacementConflictException(conflict);
        }
    }
    public static String requestHash(long memberId, OrderPlacementCommand command) {
        String normalized = memberId + "\n" + command.addressId() + "\n" + command.memberCouponId() + "\n" + command.requestedPoints();
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256不可用", ex); }
    }
}
