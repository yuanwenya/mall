package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import com.rabbitmq.client.Channel;import org.springframework.amqp.core.*;
import java.lang.reflect.Proxy;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class ProductReceiverTest {
 static class Work extends SearchWorkDao {
  final List<String> calls=new ArrayList<>();boolean unavailable,conflict;
  Work(){super(null,null);}
  @Override public void receive(ProductChange e){calls.add("receive");if(unavailable)throw new SearchFailure("DB offline");if(conflict)throw new IllegalArgumentException("conflict");calls.add("committed");}
  @Override public void poison(byte[] raw,String hash){calls.add("retained");}
 }
 void deliver(Work w,byte[] raw,List<String> calls)throws Exception{
  var receiver=new ProductChangedReceiver(w,IndexRepositoryTest.JSON,()->calls.add("pause"));
  var p=new MessageProperties();p.setDeliveryTag(1);
  var c=(Channel)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Channel.class},(o,m,a)->{calls.add(m.getName());return null;});
  receiver.onMessage(new Message(raw,p),c);
 }
 byte[] valid()throws Exception{return IndexRepositoryTest.JSON.writeValueAsBytes(new ProductChange("event_0001",1,2).wire());}
 @Test void ackAfterPersistentHandoff()throws Exception{var w=new Work();deliver(w,valid(),w.calls);assertEquals(List.of("receive","committed","basicAck"),w.calls);}
 @Test void malformedBodyIsRetainedBeforeAck()throws Exception{var w=new Work();deliver(w,new byte[]{1},w.calls);assertEquals(List.of("retained","basicAck"),w.calls);}
 @Test void conflictingEventIsRetainedBeforeAck()throws Exception{var w=new Work();w.conflict=true;deliver(w,valid(),w.calls);assertEquals(List.of("receive","retained","basicAck"),w.calls);}
 @Test void unavailableHandoffPausesAndNeverAcks()throws Exception{var w=new Work();w.unavailable=true;deliver(w,valid(),w.calls);assertEquals(List.of("receive","pause","basicNack"),w.calls);}
}

