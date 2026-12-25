package com.yuan.mallportal.member;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.pricing.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CouponCandidateTest {
    final MemberIdentity member=new MemberIdentity(8,"sample","member",2);
    final Instant now=Instant.parse("2026-12-01T00:00:00Z");
    boolean broken;
    final List<PromotionResult> lines=List.of(new PromotionPricingService(new PricingService())
            .calculateStacked(new SkuPriceInput(101,new BigDecimal("100"),1),null,null));
    CouponCandidateService service() {
        var query=new MemberCouponQueryService(null,null) {
            @Override public MemberCouponPage list(MemberIdentity identity,Integer page,Integer size) {
                assertEquals(member,identity);
                var items=new ArrayList<MemberCouponListItem>();
                for(long id=1;id<=5;id++) items.add(new MemberCouponListItem(id,id,"test",MemberCoupon.State.AVAILABLE,
                        "ALL",BigDecimal.ZERO,BigDecimal.TEN,1,null,null));
                return new MemberCouponPage(items,200,2,5);
            }
        };
        var read=new MemberCouponReadService(null) {
            @Override public LoadedCoupon loadOwnedAvailable(long id,long owner) {
                assertEquals(8,owner);
                if(broken) throw new IllegalStateException("database unavailable");
                if(id==5) throw new IllegalArgumentException("no longer available");
                var scope=id==3?new CouponScope(CouponScope.Type.SKU,Set.of(999L)):new CouponScope(CouponScope.Type.ALL,Set.of());
                var definition=new CouponDefinition(id,scope,new CouponAmountRule(id==2?new BigDecimal("200"):BigDecimal.ZERO,BigDecimal.TEN),
                        new CouponValidity(true,now.minusSeconds(10),id==4?now.minusSeconds(1):now.plusSeconds(10)));
                return new LoadedCoupon(new MemberCoupon(id,owner,id,MemberCoupon.State.AVAILABLE),definition);
            }
        };
        return new CouponCandidateService(query,read,new CouponPricingService(new CouponScopeService(),new DiscountAllocator(),Clock.fixed(now,ZoneOffset.UTC)));
    }
    @Test void filtersThresholdScopeExpiryAndChangedStateUsingRealPricing() {
        var result=service().list(member,lines,2,5);
        assertEquals(List.of(1L),result.items().stream().map(MemberCouponListItem::memberCouponId).toList());
        assertEquals(200,result.totalOwned()); assertEquals(2,result.pageNum());
    }
    @Test void infrastructureFailureIsNotHiddenAsEmptyCandidates() {
        broken=true; assertThrows(IllegalStateException.class,()->service().list(member,lines,2,5));
    }
    @Test void invalidPageIsRejectedByCommandAndMissingLinesFail() {
        assertThrows(IllegalArgumentException.class,()->new com.yuan.mallportal.member.web.ConfirmOrderCommand(0L,null,0,20));
        assertThrows(IllegalStateException.class,()->service().list(member,List.of(),1,20));
    }
}
