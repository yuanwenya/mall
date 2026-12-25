package com.yuan.mallportal.member;

import com.yuan.mallcartwriteapi.OrderMessagingConfiguration;
import com.yuan.mallportal.messaging.*;
import com.yuan.mallportal.lifecycle.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Proxy;
import java.sql.*;
import java.time.Clock;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import static org.junit.jupiter.api.Assertions.*;

/** Full messaging bean graph with disabled broker lifecycle and a DataSource that forbids all connections. */
class MessagingWiringTest {
 @org.springframework.context.annotation.Configuration(proxyBeanMethods=false)
 @EnableTransactionManagement
 static class Proxies {}
 @Test void enabledConfigurationBuildsProxiesAndManualAckWithoutOpeningResources()throws Exception{
  var sql=new org.apache.ibatis.session.Configuration();
  sql.setEnvironment(new Environment("offline",new SpringManagedTransactionFactory(),new AbstractDataSource(){
   public Connection getConnection(){throw new AssertionError("No JDBC permitted");}
   public Connection getConnection(String u,String p){throw new AssertionError("No JDBC permitted");}
  }));
  try(var in=getClass().getClassLoader().getResourceAsStream("mapper/MessagingDao.xml")){new XMLMapperBuilder(in,sql,"messaging",sql.getSqlFragments()).parse();}
  try(var c=new AnnotationConfigApplicationContext()){
   c.getEnvironment().getPropertySources().addFirst(new MapPropertySource("offline-only",Map.of("mall.messaging.enabled","true","mall.messaging.consumer-enabled","false","RABBITMQ_PASSWORD","test-only-not-a-real-broker-password")));
   c.registerBean(BeanPostProcessor.class,()->new BeanPostProcessor(){@Override public Object postProcessBeforeInitialization(Object bean,String name){if(bean instanceof RabbitAdmin admin)admin.setAutoStartup(false);return bean;}});
   c.registerBean(ObjectMapper.class,()->new ObjectMapper());c.registerBean(Clock.class,()->MessagingPublisherTest.CLOCK);
   c.registerBean(SqlSessionFactory.class,()->new SqlSessionFactoryBuilder().build(sql));
   c.registerBean(PlatformTransactionManager.class,()->new OrderLifecycleTest.Fixture().manager);
   c.registerBean(OrderCancelTxService.class,()->new OrderCancelTxService(null,null,null,MessagingPublisherTest.CLOCK));
   c.registerBean(OrderLifecycleMapper.class,()->(OrderLifecycleMapper)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->{throw new AssertionError("No mapper execution");}));
   c.register(Proxies.class,OrderMessagingConfiguration.class);c.refresh();
   assertTrue(AopUtils.isAopProxy(c.getBean(InboxTxService.class)));
   assertTrue(AopUtils.isAopProxy(c.getBean(OutboxClaimService.class)));
   assertTrue(AopUtils.isAopProxy(c.getBean(MessageFailureTxService.class)));
   var container=c.getBean(SimpleMessageListenerContainer.class);
   assertEquals(AcknowledgeMode.MANUAL,container.getAcknowledgeMode());assertFalse(container.isRunning());
   assertArrayEquals(new String[]{OrderRabbitTopology.CANCEL_QUEUE,OrderRabbitTopology.EVENT_QUEUE},container.getQueueNames());
   assertEquals(3,c.getBean(ThreadPoolTaskScheduler.class).getScheduledThreadPoolExecutor().getCorePoolSize());
   assertNotNull(c.getBean(CancelOrderReceiver.class));assertNotNull(c.getBean(MessagingDao.class));
  }
 }
}
