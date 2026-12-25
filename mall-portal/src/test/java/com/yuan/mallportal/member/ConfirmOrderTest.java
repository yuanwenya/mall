package com.yuan.mallportal.member;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallcartwriteapi.web.PublicConfirmOrderController;
import com.yuan.mallportal.member.model.*;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.*;
import com.yuan.mallportal.pricing.CheckoutQuote;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
/** Tests aggregation only; existing pricing tests verify amounts. No external resources. */
class ConfirmOrderTest {
    final MemberIdentity member = new MemberIdentity(8,"sample","member",2);
    final CheckoutQuote quote = new CheckoutQuote(new com.yuan.mallportal.pricing.PromotionPreviewResult(List.of(),null,null,null),null,null,null,false);
    int plain, coupon, reads;
    boolean reject;
    ConfirmOrderService service() {
        var pricing = new MemberCheckoutService(null,null,null,null) {
            @Override public CheckoutQuote quoteCartWithoutCoupon(MemberIdentity id, Long points) {
                assertEquals(member,id); assertEquals(0L,points); plain++;
                if (reject) throw new IllegalArgumentException("empty cart"); return quote;
            }
            @Override public CheckoutQuote quoteCartWithCoupon(MemberIdentity id, Long points, Long key) {
                assertEquals(member,id); assertEquals(12L,key); coupon++; return quote;
            }
        };
        var addresses = new MemberAddressService(null,null) {
            @Override public List<MemberReceiveAddress> list(MemberIdentity id) {
                assertEquals(member,id); reads++; return List.of();
            }
        };
        var candidates = new CouponCandidateService(null,null,null) {
            @Override public CouponCandidatePage list(MemberIdentity id, java.util.List<com.yuan.mallportal.pricing.PromotionResult> lines, Integer page, Integer size) {
                return new CouponCandidatePage(List.of(),0,1,20);
            }
        };
        return new ConfirmOrderService(pricing,addresses,candidates);
    }
    @Test void noCouponUsesExistingPlainQuoteAndAllowsNoAddress() {
        var result=service().confirm(member,new ConfirmOrderCommand(0L,null));
        assertSame(quote,result.quote()); assertTrue(result.addresses().isEmpty());
        assertEquals(1,plain); assertEquals(0,coupon); assertEquals(1,reads);
    }
    @Test void selectedCouponUsesExistingCouponPath() {
        service().confirm(member,new ConfirmOrderCommand(0L,12L));
        assertEquals(1,coupon); assertEquals(0,plain);
    }
    @Test void failedQuoteDoesNotReturnPartialConfirmation() {
        reject=true; assertThrows(IllegalArgumentException.class,
                ()->service().confirm(member,new ConfirmOrderCommand(0L,null)));
        assertEquals(0,reads);
    }
    @Test void inputAndResultRejectMissingData() {
        assertThrows(IllegalArgumentException.class,()->new ConfirmOrderCommand(null,null));
        assertThrows(IllegalArgumentException.class,()->new ConfirmOrderCommand(0L,0L));
        assertThrows(IllegalArgumentException.class,()->service().confirm(member,null));
        assertThrows(NullPointerException.class,()->new ConfirmOrderView(null,List.of(),new CouponCandidatePage(List.of(),0,1,20)));
    }
    @Test void mvcValidatesBodyAndUsesMemberReader() throws Exception {
        var reader=new MemberSessionReader(new StpLogic("member")) {
            @Override public MemberIdentity current() {return member;}
        };
        var mvc=MockMvcBuilders.standaloneSetup(new PublicConfirmOrderController(reader,service()))
                .setControllerAdvice(new MemberCheckoutExceptionHandler()).build();
        assertEquals(200,mvc.perform(post("/order/generateConfirmOrder").contentType("application/json")
                .content("{\"requestedPoints\":0}")).andReturn().getResponse().getStatus());
        assertEquals(400,mvc.perform(post("/order/generateConfirmOrder").contentType("application/json")
                .content("{}")).andReturn().getResponse().getStatus());
    }
}
