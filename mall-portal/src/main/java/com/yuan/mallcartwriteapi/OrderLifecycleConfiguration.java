package com.yuan.mallcartwriteapi;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallcartwriteapi.web.*;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.beans.factory.annotation.Value;
@Configuration(proxyBeanMethods=false)
@EnableScheduling
@Import({OrderResourcesService.class,OrderCancelTxService.class,OrderReadService.class,
 OrderLifecycleController.class,OrderLifecycleExceptionHandler.class,SandboxPaymentConfiguration.class})
public class OrderLifecycleConfiguration {
 @Bean public MapperFactoryBean<OrderLifecycleMapper> orderLifecycleMapper(SqlSessionFactory f){var bean=new MapperFactoryBean<>(OrderLifecycleMapper.class);bean.setSqlSessionFactory(f);return bean;}
 @Bean public ExpiryScanSettings expiryScanSettings(
  @Value("${mall.order.expiry-scan-page-size:20}")int size,
  @Value("${mall.order.expiry-scan-max-pages:5}")int pages,
  @Value("${mall.order.expiry-scan-instance:local}")String instance){return new ExpiryScanSettings(size,pages,instance);}
 @Bean public OrderExpiryService orderExpiryService(OrderLifecycleMapper mapper,OrderCancelTxService cancel,java.time.Clock clock,ExpiryScanSettings settings){return new OrderExpiryService(mapper,cancel,clock,settings);}
 @Bean public ExpiredOrderScanJob expiryJob(OrderExpiryService expiry,@Value("${mall.order.expiry-scan-enabled:${mall.messaging.enabled:false}}")boolean enabled){return new ExpiredOrderScanJob(expiry,enabled);}
}
