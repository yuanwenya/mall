package com.yuan.mallportal.messaging;
import org.springframework.amqp.core.*;
public final class OrderRabbitTopology {
 public static final String TTL_EXCHANGE="mall.order.direct.ttl", TTL_ROUTE="mall.order.cancel.ttl", WAIT="mall.order.cancel.ttl";
 public static final String CANCEL_EXCHANGE="mall.order.direct", CANCEL_ROUTE="mall.order.cancel", CANCEL_QUEUE="mall.order.cancel";
 public static final String EVENT_EXCHANGE="mall.order.events", EVENT_QUEUE="mall.order.lifecycle";
 private OrderRabbitTopology(){}
 public static Declarables declarations(long ttl,String waitQueue){
  if(ttl<1000||ttl>86400000||waitQueue==null||!waitQueue.matches("[A-Za-z0-9_.-]{1,128}")||(ttl!=1800000&&WAIT.equals(waitQueue)))throw new IllegalArgumentException("Different TTL requires a distinct wait queue");
  var delay=new DirectExchange(TTL_EXCHANGE,true,false);
  var cancel=new DirectExchange(CANCEL_EXCHANGE,true,false);
  var events=new DirectExchange(EVENT_EXCHANGE,true,false);
  var wait=QueueBuilder.durable(waitQueue).withArgument("x-queue-type","classic").ttl((int)ttl)
    .deadLetterExchange(CANCEL_EXCHANGE).deadLetterRoutingKey(CANCEL_ROUTE).build();
  var target=QueueBuilder.durable(CANCEL_QUEUE).withArgument("x-queue-type","classic").build();
  var audit=QueueBuilder.durable(EVENT_QUEUE).withArgument("x-queue-type","classic").build();
  return new Declarables(delay,cancel,events,wait,target,audit,
   BindingBuilder.bind(wait).to(delay).with(TTL_ROUTE),BindingBuilder.bind(target).to(cancel).with(CANCEL_ROUTE),
   BindingBuilder.bind(audit).to(events).with("ORDER_PAID"),BindingBuilder.bind(audit).to(events).with("ORDER_CANCELLED"),
   BindingBuilder.bind(audit).to(events).with("REFUND_REQUIRED"));
 }
}

