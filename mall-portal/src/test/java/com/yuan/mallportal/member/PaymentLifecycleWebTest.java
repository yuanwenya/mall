package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.SandboxPaymentConfiguration;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.session.MemberSessionReader;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Standalone binding/verification and isolated profile assembly. No Boot startup, DB or Redis. */
class PaymentLifecycleWebTest {
    static final String SECRET="unit_test_only_payment_secret_123456";
    final ObjectMapper json=new ObjectMapper().findAndRegisterModules();
    final PaymentFact fact=OrderLifecycleTest.fact("event_0001","payment_0001");
    final MemberSessionReader reader=new MemberSessionReader(new StpLogic("member")) {
        @Override public MemberIdentity current(){return OrderLifecycleTest.MEMBER;}
    };
    int confirms;
    final OrderPaymentTxService tx=new OrderPaymentTxService(null,null,OrderLifecycleTest.CLOCK) {
        @Override public LifecycleResult confirmPaid(PaymentFact f){confirms++;return new LifecycleResult(42,1,"PAID");}
    };
    final OrderReadService orders=new OrderReadService(null,null) {
        @Override public OrderState ownedBySn(MemberIdentity member,String sn){return new OrderState(42,8,sn,0,BigDecimal.TEN,null,0,OrderLifecycleTest.NOW,null);}
    };
    MockMvc mvc(PaymentAdapter adapter){return MockMvcBuilders.standaloneSetup(new PaymentController(new PaymentNotifyVerifier(SECRET,"mall_learning"),adapter,tx,reader,orders)).setControllerAdvice(new OrderLifecycleExceptionHandler()).addFilters(new CartTraceIdFilter()).build();}
    String sign()throws Exception{var m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return HexFormat.of().formatHex(m.doFinal(fact.canonical().getBytes(StandardCharsets.UTF_8)));}
    @Test void signedCallbackNeedsNoMemberTokenAndReturnsAfterConfirmation()throws Exception{var a=new SandboxPaymentAdapter();var r=mvc(a).perform(post("/payment/notify").contentType("application/json").header("X-Payment-Signature",sign()).content(json.writeValueAsBytes(fact))).andReturn().getResponse();assertEquals(200,r.getStatus());assertEquals(1,confirms);assertEquals(fact,a.query(fact.orderSn()));assertNotNull(r.getHeader("X-Trace-Id"));}
    @Test void missingOrForgedSignatureNeverCallsTransaction()throws Exception{var m=mvc(new SandboxPaymentAdapter());assertEquals(400,m.perform(post("/payment/notify").contentType("application/json").content(json.writeValueAsBytes(fact))).andReturn().getResponse().getStatus());assertEquals(403,m.perform(post("/payment/notify").contentType("application/json").header("X-Payment-Signature","0".repeat(64)).content(json.writeValueAsBytes(fact))).andReturn().getResponse().getStatus());assertEquals(0,confirms);}
    @Test void unknownQueryDoesNotPretendPaymentSucceeded()throws Exception{var r=mvc(new SandboxPaymentAdapter()).perform(get("/payment/query/order42")).andReturn().getResponse();assertEquals(200,r.getStatus());assertEquals("UNKNOWN",json.readTree(r.getContentAsByteArray()).path("providerStatus").asText());assertEquals(0,confirms);}
    @Test void providerQueryFailureReturns503AndPreservesCause()throws Exception{var original=new IllegalStateException("offline simulation");PaymentAdapter a=new SandboxPaymentAdapter(){@Override public PaymentFact query(String sn){throw original;}};var result=mvc(a).perform(get("/payment/query/order42")).andReturn();assertEquals(503,result.getResponse().getStatus());assertSame(original,result.getResolvedException().getCause());}
    @Test void sandboxConfigurationIsAbsentWithoutLocalOrTestProfile(){try(var c=new AnnotationConfigApplicationContext()){c.register(SandboxPaymentConfiguration.class);c.refresh();assertTrue(c.getBeansOfType(PaymentAdapter.class).isEmpty());assertTrue(c.getBeansOfType(PaymentController.class).isEmpty());}}
    @Test void localProfileActuallyAssemblesSandboxAndDisabledRefundJob(){try(var c=new AnnotationConfigApplicationContext()){
        c.getEnvironment().setActiveProfiles("local");
        c.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",Map.of("MALL_SANDBOX_PAYMENT_SECRET",SECRET)));
        c.registerBean(OrderLifecycleMapper.class,()->(OrderLifecycleMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->{throw new AssertionError("unexpected mapper call "+m.getName());}));
        c.registerBean(java.time.Clock.class,()->OrderLifecycleTest.CLOCK);
        c.registerBean(OrderResourcesService.class,()->new OrderResourcesService(c.getBean(OrderLifecycleMapper.class)));
        c.registerBean(MemberSessionReader.class,()->reader);c.registerBean(OrderReadService.class,()->orders);
        c.register(SandboxPaymentConfiguration.class);c.refresh();
        assertNotNull(c.getBean(PaymentController.class));assertInstanceOf(SandboxPaymentAdapter.class,c.getBean(PaymentAdapter.class));
        c.getBean(SandboxPaymentConfiguration.RefundJob.class).tick();
    }}
}
