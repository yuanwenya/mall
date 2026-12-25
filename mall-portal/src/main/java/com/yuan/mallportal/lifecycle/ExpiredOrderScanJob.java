package com.yuan.mallportal.lifecycle;
import org.springframework.scheduling.annotation.Scheduled;
/** Each order enters another bean's transaction proxy; this job owns no outer transaction. */
public class ExpiredOrderScanJob {
 private final OrderExpiryService service;private final boolean enabled;
 public ExpiredOrderScanJob(OrderExpiryService s,boolean enabled){service=s;this.enabled=enabled;}
 @Scheduled(fixedDelayString="${mall.order.expiry-scan-delay-ms:30000}",
  initialDelayString="${mall.order.expiry-scan-initial-delay-ms:10000}")
 public void scanPage(){if(enabled)service.scanWindow();}
}

