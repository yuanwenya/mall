package com.yuan.mallcartwriteapi;
import com.yuan.mallportal.messaging.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.*;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mall.messaging.enabled",havingValue="true")
@Import({OutboxClaimService.class,InboxTxService.class,MessageFailureTxService.class,OutboxDispatchJob.class,InboxRecoveryJob.class,CancelOrderReceiver.class,RabbitEventPublisher.class})
public class OrderMessagingConfiguration {
 @Bean(name="taskScheduler",destroyMethod="shutdown")
 public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler orderMessageScheduler(){
  var scheduler=new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();scheduler.setPoolSize(3);
  scheduler.setThreadNamePrefix("mall-order-job-");scheduler.setRemoveOnCancelPolicy(true);return scheduler;
 }
 @Bean public MapperFactoryBean<MessagingDao> messagingDao(SqlSessionFactory factory){var bean=new MapperFactoryBean<>(MessagingDao.class);bean.setSqlSessionFactory(factory);return bean;}
 @Bean public EventCodec orderEventCodec(ObjectMapper mapper){return new EventCodec(mapper);}
 @Bean public Declarables orderMessagingTopology(@Value("${mall.messaging.timeout-ms:1800000}")long ttl,@Value("${mall.messaging.wait-queue:mall.order.cancel.ttl}")String queue){return OrderRabbitTopology.declarations(ttl,queue);}
 @Bean(destroyMethod="destroy")
 public CachingConnectionFactory orderRabbitConnectionFactory(
   @Value("${RABBITMQ_HOST:127.0.0.1}")String host,@Value("${RABBITMQ_PORT:5673}")int port,
   @Value("${RABBITMQ_USER:mall_learning}")String user,@Value("${RABBITMQ_PASSWORD}")String password,
   @Value("${RABBITMQ_VHOST:/mall-rebuild-learning}")String vhost){
  if(password.isBlank()||user.isBlank()||vhost.isBlank()||"/".equals(vhost))throw new IllegalArgumentException("Dedicated Rabbit user/vhost and password required");
  var factory=new CachingConnectionFactory(host,port);factory.setUsername(user);factory.setPassword(password);factory.setVirtualHost(vhost);
  factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);factory.setPublisherReturns(true);
  factory.setConnectionTimeout(5000);factory.getRabbitConnectionFactory().setChannelRpcTimeout(5000);
  return factory;
 }
 @Bean public RabbitTemplate orderRabbitTemplate(CachingConnectionFactory factory){var t=new RabbitTemplate(factory);t.setMandatory(true);return t;}
 @Bean public RabbitAdmin orderRabbitAdmin(CachingConnectionFactory factory){return new RabbitAdmin(factory);}
 @Bean(destroyMethod="close") public ConsumerPause orderConsumerPause(ObjectProvider<SimpleMessageListenerContainer> provider){return new ConsumerPause(provider::getObject);}
 @Bean public SimpleMessageListenerContainer orderMessageContainer(CachingConnectionFactory factory,RabbitAdmin admin,CancelOrderReceiver receiver,
    @Value("${mall.messaging.consumer-enabled:true}")boolean enabled){
  var container=new SimpleMessageListenerContainer(factory);
  container.setAmqpAdmin(admin);container.setQueueNames(OrderRabbitTopology.CANCEL_QUEUE,OrderRabbitTopology.EVENT_QUEUE);
  container.setMessageListener(receiver);container.setAcknowledgeMode(AcknowledgeMode.MANUAL);
  container.setChannelTransacted(false);container.setPrefetchCount(1);container.setConcurrentConsumers(1);
  container.setDefaultRequeueRejected(false);container.setMissingQueuesFatal(true);container.setForceStop(true);
  container.setAutoStartup(enabled);return container;
 }
}

