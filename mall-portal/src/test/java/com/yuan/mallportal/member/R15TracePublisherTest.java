package com.yuan.mallportal.member;
import com.yuan.mallportal.messaging.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import java.time.*;
import org.slf4j.MDC;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class R15TracePublisherTest {
 @Test void orderPublisherPropagatesDurableTraceWithoutChangingEventSchema(){
  String trace="c".repeat(32);var now=LocalDateTime.of(2026,12,13,0,0);
  var row=new OutboxMessage(1,"r15_event_0001",1,1,"ORDER_PAID","{\"orderId\":1}",1,now,null,"attempt",trace);
  var codec=new EventCodec(new com.fasterxml.jackson.databind.ObjectMapper());
  var rabbit=new RabbitTemplate(){@Override public void send(String x,String key,Message message,CorrelationData correlation){
   assertEquals(trace,message.getMessageProperties().getHeader("X-Trace-Id"));
   assertEquals("ORDER_PAID",codec.decode(message.getBody()).eventType());
   assertEquals(trace,MDC.get("traceId"));correlation.getFuture().complete(new CorrelationData.Confirm(true,null));
  }};
  MDC.put("traceId","outer");
  try{
   assertTrue(new RabbitEventPublisher(rabbit,codec,Clock.systemUTC()).publish(row).accepted());
   assertEquals("outer",MDC.get("traceId"));
  }finally{MDC.clear();}
 }
}
