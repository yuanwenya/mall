package com.yuan.mallportal.member.model;

import com.yuan.mallportal.pricing.SkuSelection;
import java.util.List;
import java.util.Objects;

/** One read result, not a database transaction or reservation guarantee. Internal use only. */
public record CartCheckoutSnapshot(MemberAccount account, List<SkuSelection> items) {
    public CartCheckoutSnapshot {
        Objects.requireNonNull(account);
        items = List.copyOf(items);
    }
}
