package com.yuan.mallcartwriteapi;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallcartwriteapi.web.PaymentController;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
@Configuration(proxyBeanMethods=false)
@Profile({"local","test","sandbox"})
@Import({OrderPaymentTxService.class,RefundCompensationTxService.class,RefundCompensationService.class,PaymentController.class})
public class SandboxPaymentConfiguration {
 @Bean public PaymentAdapter paymentAdapter(){return new SandboxPaymentAdapter();}
 @Bean public PaymentNotifyVerifier paymentNotifyVerifier(
  @Value("${MALL_SANDBOX_PAYMENT_SECRET:}")String secret,@Value("${MALL_SANDBOX_MERCHANT:mall_learning}")String merchant){return new PaymentNotifyVerifier(secret,merchant);}
 @Bean public RefundJob refundJob(RefundCompensationService service,@Value("${mall.payment.refund-job-enabled:false}")boolean enabled){return new RefundJob(service,enabled);}
 public static class RefundJob {
  private final RefundCompensationService service;private final boolean enabled;
  public RefundJob(RefundCompensationService s,boolean e){service=s;enabled=e;}
  @Scheduled(fixedDelayString="${mall.payment.refund-job-delay-ms:30000}")public void tick(){if(enabled)service.runBatch();}
 }
}
