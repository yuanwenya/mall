package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.beans.factory.config.BeanPostProcessor;import org.springframework.core.env.MapPropertySource;
import org.springframework.amqp.rabbit.core.RabbitAdmin;import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;import org.springframework.amqp.core.AcknowledgeMode;
import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class SearchWiringTest {
 AnnotationConfigApplicationContext context(boolean enabled){
  var c=new AnnotationConfigApplicationContext();c.getEnvironment().getPropertySources().addFirst(new MapPropertySource("offline",Map.of("mall.search.enabled",Boolean.toString(enabled),"mall.search.es-url","http://127.0.0.1:1","RABBITMQ_PASSWORD","unit_test_only_not_a_real_password")));
  c.registerBean(com.fasterxml.jackson.databind.ObjectMapper.class,()->new com.fasterxml.jackson.databind.ObjectMapper());
  c.registerBean(SearchWorkDao.class,()->new ProjectionFlowTest.Work());c.registerBean(ProductProjectionDao.class,()->new ProjectionFlowTest.Products());
  c.registerBean(BeanPostProcessor.class,()->new BeanPostProcessor(){@Override public Object postProcessBeforeInitialization(Object b,String n){if(b instanceof RabbitAdmin a)a.setAutoStartup(false);if(b instanceof SimpleMessageListenerContainer l)l.setAutoStartup(false);return b;}});
  c.register(SearchConfiguration.class,SearchMessagingConfiguration.class);return c;
 }
 @Test void defaultDisabledMessagingDoesNotBuildRabbitResources(){try(var c=context(false)){c.refresh();assertTrue(c.getBeansOfType(CachingConnectionFactory.class).isEmpty());assertNotNull(c.getBean(ProductSearchService.class));}}
 @Test void enabledBeanGraphHasManualAckAndBothBackgroundJobsWithoutConnecting(){try(var c=context(true)){c.refresh();assertNotNull(c.getBean(ProductEventRelay.class));assertNotNull(c.getBean(ProductIndexSyncService.class));var l=c.getBean(SimpleMessageListenerContainer.class);assertFalse(l.isRunning());assertEquals(AcknowledgeMode.MANUAL,l.getAcknowledgeMode());assertArrayEquals(new String[]{"mall.product.search"},l.getQueueNames());}}
}

