package com.yuan.mallportal.member;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.web.OrderPlacementCommand;
import com.yuan.mallportal.pricing.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.lang.reflect.*;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;

/** Full service orchestration/proxy checks, with memory resources. Not actual JDBC atomicity. */
class OrderPlacementTransactionTest {
    static final MemberIdentity MEMBER=new MemberIdentity(8,"sample","member",2);
    static final OrderPlacementCommand COMMAND=new OrderPlacementCommand("learning_key_0001",1L,null,0L);
    static class State implements SmartTransactionObject {
        boolean active, rollback; public boolean isRollbackOnly(){return rollback;} public void flush(){}
    }
    static class Fixture {
        int stock, items, frozen, events, commits, rollbacks; boolean deleted;
        String fail=""; PlacedOrderRow order;
        final State state=new State(); final AbstractPlatformTransactionManager manager;
        final OrderPlacementTxService service;
        @SuppressWarnings("unchecked") <T>T mapper(Class<T> type,InvocationHandler handler){return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class[]{type},handler);}
        @SuppressWarnings("unchecked") <T>T proxy(T target){
            var i=new TransactionInterceptor(); i.setTransactionManager(manager);
            i.setTransactionAttributeSource(new AnnotationTransactionAttributeSource()); i.afterPropertiesSet();
            var p=new ProxyFactory(target);p.setProxyTargetClass(true);p.addAdvice(i);return (T)p.getProxy();
        }
        Fixture(){
            manager=new AbstractPlatformTransactionManager(){
                int[] before; boolean beforeDeleted; PlacedOrderRow beforeOrder;
                protected Object doGetTransaction(){return state;}
                protected boolean isExistingTransaction(Object t){return state.active;}
                protected void doBegin(Object t,TransactionDefinition d){state.active=true;state.rollback=false;
                    before=new int[]{stock,items,frozen,events};beforeDeleted=deleted;beforeOrder=order;}
                protected void doCommit(DefaultTransactionStatus s){commits++;}
                protected void doRollback(DefaultTransactionStatus s){stock=before[0];items=before[1];frozen=before[2];events=before[3];deleted=beforeDeleted;order=beforeOrder;rollbacks++;}
                protected void doSetRollbackOnly(DefaultTransactionStatus s){state.rollback=true;}
                protected void doCleanupAfterCompletion(Object t){state.active=false;state.rollback=false;}
            };
            var cart=new CartItem(201,8,101,1,1,3);
            var place=mapper(OrderPlacementMapper.class,(p,m,a)->{
                assertTrue(state.active);
                return switch(m.getName()){
                    case "lockMember"->8L;
                    case "findByKey"->order;
                    case "lockCheckedCart"->deleted?List.of():List.of(cart);
                    case "deleteCartRow"->{deleted=true;yield fail.equals("cart")?0:1;}
                    case "insertTimeout"->{events++;yield fail.equals("outbox")?0:1;}
                    default->throw new AssertionError(m.getName());};
            });
            var writes=mapper(OrderWriteMapper.class,(p,m,a)->{
                if(m.getName().equals("insertOrder")){
                    var r=(OrderInsert)a[0];r.setId(42L);var d=r.getDraft();
                    order=new PlacedOrderRow(42,8,d.orderSn(),d.requestHash(),0,d.payAmount(),d.expireAt());
                    return fail.equals("head")?0:1;
                }
                items=((List<?>)a[1]).size();return fail.equals("items")?0:items;
            });
            var meta=mapper(OrderSnapshotMapper.class,(p,m,a)->List.of(new OrderSkuSnapshot(101,1,"name","code","{}",BigDecimal.valueOf(100))));
            var checkout=new MemberCheckoutService(null,null,null,null){
                @Override public CheckoutQuote quoteWithoutCoupon(MemberIdentity i,List<SkuSelection>s,Long points){
                    var n=BigDecimal.valueOf(100);var z=BigDecimal.ZERO;
                    var promo=new PromotionPreviewResult(List.of(new PromotionResult(101,1,n,n,z,n,List.of())),n,z,n);
                    var coupon=new CouponCheckoutResult(List.of(new CouponCheckoutLine(101,n,z,n)),n,z,n);
                    var integration=new IntegrationPricingResult(0,n,z,n,List.of(new DiscountShare(101,n,z,n)));
                    return new CheckoutQuote(promo,coupon,integration,new CheckoutAmountResult(integration,z,n),false);
                }
            };
            var addresses=new MemberAddressService(null,null){
                @Override public MemberReceiveAddress getItem(MemberIdentity i,long id){return new MemberReceiveAddress(id,8,"n","p",0,"","p","c","r","d");}
            };
            var stocks=proxy(new OrderStockReservationService(new CheckoutItemNormalizer(),(id,qty)->{stock+=qty;return fail.equals("stock")?0:1;}));
            var benefits=proxy(new OrderBenefitHoldService(mapper(OrderBenefitMapper.class,(p,m,a)->{frozen++;return fail.equals("benefits")?0:1;})));
            // An explicit stage failure also tests rollback when no points/coupon were requested.
            var benefitStage=new OrderBenefitHoldService(null){
                @Override public void hold(long member,long auth,long orderId,Long coupon,long points,LocalDateTime now){
                    benefits.hold(member,auth,orderId,coupon,points,now);
                    if(fail.equals("benefits"))throw new IllegalStateException("benefit stage failed");
                }
            };
            service=proxy(new OrderPlacementTxService(place,writes,meta,checkout,addresses,new OrderSnapshotAssembler(),stocks,benefitStage,
                    Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"),ZoneOffset.UTC)));
        }
        OrderPlacementView place(){return service.place(MEMBER,COMMAND,OrderPlacementFacade.requestHash(8,COMMAND));}
    }
    @Test void successCommitsAllResourcesAndSameKeyRetryDoesNotConsumeAgain(){
        var f=new Fixture();var first=f.place();var retry=f.place();
        assertEquals(first,retry);assertEquals(1,f.stock);assertEquals(1,f.items);assertEquals(1,f.events);assertTrue(f.deleted);
        assertEquals(42,first.orderId());assertEquals(2,f.commits);
    }
    @Test void everyLateStageFailureRestoresOrderStockItemsBenefitsCartAndOutbox(){
        for(String stage:List.of("head","stock","items","benefits","cart","outbox")){
            var f=new Fixture();f.fail=stage;assertThrows(RuntimeException.class,f::place,stage);
            assertNull(f.order,stage);assertEquals(0,f.stock,stage);assertEquals(0,f.items,stage);
            assertEquals(0,f.frozen,stage);assertEquals(0,f.events,stage);assertFalse(f.deleted,stage);assertEquals(0,f.commits,stage);
        }
    }
    @Test void sameKeyDifferentParametersConflictsBeforeReadingDeletedCart(){
        var f=new Fixture();f.place();var changed=new OrderPlacementCommand(COMMAND.requestKey(),2L,null,0L);
        assertThrows(com.yuan.mallportal.member.exception.OrderPlacementConflictException.class,
                ()->f.service.place(MEMBER,changed,OrderPlacementFacade.requestHash(8,changed)));
        assertEquals(1,f.stock);assertEquals(1,f.events);
    }
    @Test void normalizedRequestHashDoesNotDependOnDynamicCartOrTime(){
        assertEquals(OrderPlacementFacade.requestHash(8,COMMAND),OrderPlacementFacade.requestHash(8,
                new OrderPlacementCommand(" learning_key_0001 ",1L,null,0L)));
        assertNotEquals(OrderPlacementFacade.requestHash(8,COMMAND),OrderPlacementFacade.requestHash(9,COMMAND));
    }
}
