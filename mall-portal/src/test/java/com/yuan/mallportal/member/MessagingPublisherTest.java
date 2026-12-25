package com.yuan.mallportal.member;
import com.yuan.mallportal.messaging.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MessagingPublisherTest {
 static final Clock CLOCK=Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"),ZoneOffset.UTC);
 static final LocalDateTime NOW=LocalDateTime.ofInstant(CLOCK.instant(),ZoneOffset.UTC);
 static final EventCodec CODEC=new EventCodec(new ObjectMapper());
 static OutboxMessage row(String type,LocalDateTime expiry){return new OutboxMessage(1,"event_0001",42,0,type,"{\"orderId\":42}",1,NOW.minusMinutes(1),expiry,"attempt_0001");}
 static class Rabbit extends RabbitTemplate {
  String exchange,key,mode="ACK";Message message;CorrelationData correlation;
  @Override public void send(String e,String k,Message m,CorrelationData c){
   exchange=e;key=k;message=m;correlation=c;
   if("THROW".equals(mode))throw new IllegalStateException("simulated disconnected broker");
   if("RETURN".equals(mode))c.setReturned(new ReturnedMessage(m,312,"NO_ROUTE",e,k));
   if("UNKNOWN".equals(mode))c.getFuture().completeExceptionally(new IllegalStateException("connection lost"));
   else c.getFuture().complete(new CorrelationData.Confirm(!"NACK".equals(mode),null));
  }
 }
 @Test void codecRoundTripHasStableCanonicalBytes(){var e=CODEC.from(row("ORDER_TIMEOUT",NOW.plusMinutes(30)));assertEquals(e,CODEC.decode(CODEC.encode(e)));assertArrayEquals(CODEC.encode(e),CODEC.encode(CODEC.decode(CODEC.encode(e))));}
 @Test void poisonUnsupportedSchemaAndOversizedBodyAreRejected(){byte[] body=CODEC.encode(CODEC.from(row("ORDER_TIMEOUT",NOW)));String s=new String(body,StandardCharsets.UTF_8);assertThrows(InvalidOrderEventException.class,()->CODEC.decode(s.replace("\"schemaVersion\":1","\"schemaVersion\":4294967297").getBytes(StandardCharsets.UTF_8)));assertThrows(InvalidOrderEventException.class,()->CODEC.decode(new byte[65537]));assertThrows(InvalidOrderEventException.class,()->CODEC.decode("{".getBytes(StandardCharsets.UTF_8)));}
 @Test void mismatchedOrderAndDuplicateJsonKeysAreRejected(){String s=new String(CODEC.encode(CODEC.from(row("ORDER_TIMEOUT",NOW))),StandardCharsets.UTF_8);assertThrows(InvalidOrderEventException.class,()->CODEC.decode(s.replace("\"orderId\":42","\"orderId\":43").getBytes(StandardCharsets.UTF_8)));assertThrows(InvalidOrderEventException.class,()->CODEC.decode(s.replace("\"schemaVersion\":1","\"schemaVersion\":1,\"schemaVersion\":1").getBytes(StandardCharsets.UTF_8)));assertThrows(InvalidOrderEventException.class,()->CODEC.decode((s+" {}").getBytes(StandardCharsets.UTF_8)));}
 @Test void futureTimeoutUsesPersistentTtlQueueAndStableEventIdentity(){var r=new Rabbit();assertTrue(new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW.plusMinutes(30))).accepted());assertEquals(OrderRabbitTopology.TTL_EXCHANGE,r.exchange);assertEquals(OrderRabbitTopology.TTL_ROUTE,r.key);assertEquals(MessageDeliveryMode.PERSISTENT,r.message.getMessageProperties().getDeliveryMode());assertEquals("event_0001",r.message.getMessageProperties().getMessageId());assertEquals("attempt_0001",r.correlation.getId());assertNull(r.message.getMessageProperties().getExpiration());}
 @Test void alreadyExpiredTimeoutBypassesAnotherFullTtl(){var r=new Rabbit();new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW));assertEquals(OrderRabbitTopology.CANCEL_EXCHANGE,r.exchange);assertEquals(OrderRabbitTopology.CANCEL_ROUTE,r.key);}
 @Test void lifecycleFactUsesSeparateObservationQueueRoute(){var r=new Rabbit();new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_PAID",NOW));assertEquals(OrderRabbitTopology.EVENT_EXCHANGE,r.exchange);assertEquals("ORDER_PAID",r.key);}
 @Test void returnedMessageIsFailureEvenWhenConfirmAckIsTrue(){var r=new Rabbit();r.mode="RETURN";var result=new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW));assertFalse(result.accepted());assertEquals("RETURNED_312",result.error());}
 @Test void nackAndUnknownDoNotBecomeSuccessfulPublish(){var r=new Rabbit();r.mode="NACK";assertFalse(new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW)).accepted());r.mode="UNKNOWN";assertThrows(IllegalStateException.class,()->new RabbitEventPublisher(r,CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW)));}
 @Test void sendingWithinAnAmbientDbTransactionIsRejected(){TransactionSynchronizationManager.setActualTransactionActive(true);try{assertThrows(IllegalStateException.class,()->new RabbitEventPublisher(new Rabbit(),CODEC,CLOCK).publish(row("ORDER_TIMEOUT",NOW)));}finally{TransactionSynchronizationManager.clear();}}
 @Test void topologyIsDurableAndDifferentTtlRequiresSeparateWaitQueue(){var d=OrderRabbitTopology.declarations(1800000,OrderRabbitTopology.WAIT);var queues=d.getDeclarablesByType(org.springframework.amqp.core.Queue.class);assertEquals(3,queues.size());assertTrue(queues.stream().allMatch(org.springframework.amqp.core.Queue::isDurable));var wait=queues.stream().filter(q->q.getName().equals(OrderRabbitTopology.WAIT)).findFirst().orElseThrow();assertEquals(1800000,wait.getArguments().get("x-message-ttl"));assertEquals(OrderRabbitTopology.CANCEL_EXCHANGE,wait.getArguments().get("x-dead-letter-exchange"));assertThrows(IllegalArgumentException.class,()->OrderRabbitTopology.declarations(60000,OrderRabbitTopology.WAIT));assertNotNull(OrderRabbitTopology.declarations(60000,"mall.order.cancel.ttl.test60"));}
}

