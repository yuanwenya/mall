package com.yuan.mallportal.messaging;
import java.time.Clock;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Correlated confirms include mandatory returns before future completion. No DB transaction here. */
public class RabbitEventPublisher {
 public record Result(boolean accepted,String error){}
 private final RabbitTemplate rabbit;private final EventCodec codec;private final Clock clock;
 public RabbitEventPublisher(RabbitTemplate r,EventCodec c,Clock k){rabbit=r;codec=c;clock=k;}
 public Result publish(OutboxMessage row){
  try(var scope=com.yuan.mallportal.deployment.TraceScope.open(row.traceId())) {
  if(TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Publish must be outside a DB transaction");
  var e=codec.from(row);
  boolean timeout=e.eventType().equals("ORDER_TIMEOUT");
  boolean expired=timeout&&!MessageTimes.now(clock).isBefore(e.expireAtUtc());
  String exchange=timeout?(expired?OrderRabbitTopology.CANCEL_EXCHANGE:OrderRabbitTopology.TTL_EXCHANGE):OrderRabbitTopology.EVENT_EXCHANGE;
  String key=timeout?(expired?OrderRabbitTopology.CANCEL_ROUTE:OrderRabbitTopology.TTL_ROUTE):e.eventType();
  var properties=new MessageProperties();properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
  properties.setContentEncoding("UTF-8");properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
  properties.setMessageId(e.eventId());properties.setCorrelationId(row.attemptId());
  if(com.yuan.mallportal.deployment.TraceScope.current()!=null)properties.setHeader("X-Trace-Id",com.yuan.mallportal.deployment.TraceScope.current());
  org.slf4j.LoggerFactory.getLogger(getClass()).info("outboxPublish eventId={} orderId={}",e.eventId(),row.aggregateId());
  var correlation=new CorrelationData(row.attemptId());
  rabbit.send(exchange,key,new Message(codec.encode(e),properties),correlation);
  try {
   var confirm=correlation.getFuture().get(5,TimeUnit.SECONDS);
   if(correlation.getReturned()!=null)return new Result(false,"RETURNED_"+correlation.getReturned().getReplyCode());
   return new Result(confirm.isAck(),confirm.isAck()?null:"BROKER_NACK");
  }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("Publish interrupted",ex);}
  catch(Exception ex){throw new IllegalStateException("Publish outcome unknown",ex);}
  }
 }
}

