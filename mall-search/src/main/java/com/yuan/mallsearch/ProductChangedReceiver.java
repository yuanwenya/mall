package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.ObjectMapper;import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import java.util.concurrent.atomic.AtomicBoolean;import java.security.*;import java.util.*;
public class ProductChangedReceiver implements ChannelAwareMessageListener {
 private final SearchWorkDao work;private final ObjectMapper json;private final Runnable pause;private final AtomicBoolean paused=new AtomicBoolean();
 public ProductChangedReceiver(SearchWorkDao w,ObjectMapper j,Runnable p){work=w;json=j;pause=p;}
 public void onMessage(Message m,Channel c)throws Exception{
  try(var scope=com.yuan.mallsearch.deployment.TraceScope.open(m.getMessageProperties().getHeaders().get("X-Trace-Id"))) {
  org.slf4j.LoggerFactory.getLogger(getClass()).info("productMessage eventId={}",m.getMessageProperties().getMessageId());
  long tag=m.getMessageProperties().getDeliveryTag();
  if(paused.get()){c.basicNack(tag,false,true);return;}
  try{
   ProductChange event;
   try{event=ProductChange.decode(m.getBody(),json);}
   catch(IllegalArgumentException bad){retain(m);c.basicAck(tag,false);return;}
   try{work.receive(event);}catch(IllegalArgumentException conflict){retain(m);}
  }catch(RuntimeException unavailable){
   if(paused.compareAndSet(false,true))pause.run();c.basicNack(tag,false,true);return;
  }
  // Persisted inbox + work responsibility, NOT proof that ES has been updated.
  c.basicAck(tag,false);
  }
 }
 private void retain(Message m){
  try{String key=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(m.getBody()));work.poison(m.getBody(),key);}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
}

