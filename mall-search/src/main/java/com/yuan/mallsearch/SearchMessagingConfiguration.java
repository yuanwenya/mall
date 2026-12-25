package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.ObjectMapper;import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;import org.springframework.amqp.rabbit.core.*;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;import java.util.concurrent.*;
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mall.search.enabled",havingValue="true")
public class SearchMessagingConfiguration {
 @Bean public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler taskScheduler(){var s=new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();s.setPoolSize(3);s.setThreadNamePrefix("mall-search-job-");return s;}
 @Bean(destroyMethod="shutdownNow") public ExecutorService searchControl(){return Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"search-consumer-control");t.setDaemon(true);return t;});}
 @Bean public ProductIndexSyncService productIndexSyncService(SearchWorkDao w,ProductProjectionDao d,ProductIndexRepository r){return new ProductIndexSyncService(w,d,r);}
 @Bean public ProductEventRelay productEventRelay(SearchWorkDao w,RabbitTemplate r,ObjectMapper j){return new ProductEventRelay(w,r,j);}
 @Bean public ProductChangedReceiver productChangedReceiver(SearchWorkDao w,ObjectMapper j,ExecutorService searchControl,ObjectProvider<SimpleMessageListenerContainer> c){return new ProductChangedReceiver(w,j,()->searchControl.execute(()->c.getObject().stop()));}
 @Bean public CachingConnectionFactory searchRabbitConnectionFactory(@Value("${RABBITMQ_HOST:127.0.0.1}")String host,@Value("${RABBITMQ_PORT:5673}")int port,@Value("${RABBITMQ_USER:mall_learning}")String user,@Value("${RABBITMQ_PASSWORD}")String password,@Value("${RABBITMQ_VHOST:/mall-rebuild-learning}")String vhost){
  if(password.isBlank()||vhost.isBlank()||"/".equals(vhost)||user.isBlank())throw new IllegalArgumentException("Dedicated Rabbit credentials required");
  var f=new CachingConnectionFactory(host,port);f.setUsername(user);f.setPassword(password);f.setVirtualHost(vhost);f.setConnectionTimeout(3000);
  f.getRabbitConnectionFactory().setChannelRpcTimeout(5000);f.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);f.setPublisherReturns(true);return f;
 }
 @Bean public RabbitTemplate searchRabbitTemplate(CachingConnectionFactory f){var t=new RabbitTemplate(f);t.setMandatory(true);return t;}
 @Bean public RabbitAdmin searchRabbitAdmin(CachingConnectionFactory f){return new RabbitAdmin(f);}
 @Bean public Declarables productTopology(){var x=new DirectExchange("mall.product.direct",true,false);var q=QueueBuilder.durable("mall.product.search").build();return new Declarables(x,q,BindingBuilder.bind(q).to(x).with("mall.product.changed"));}
 @Bean public SimpleMessageListenerContainer productMessageContainer(CachingConnectionFactory f,RabbitAdmin admin,ProductChangedReceiver receiver){
  var c=new SimpleMessageListenerContainer(f);c.setAmqpAdmin(admin);c.setQueueNames("mall.product.search");c.setMessageListener(receiver);
  c.setAcknowledgeMode(AcknowledgeMode.MANUAL);c.setPrefetchCount(1);c.setConcurrentConsumers(1);c.setForceStop(true);c.setDefaultRequeueRejected(false);return c;
 }
}

