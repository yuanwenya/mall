package com.yuan.mallportal.member;
import com.yuan.mallportal.messaging.*;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.*;
import java.lang.reflect.Proxy;
import java.io.IOException;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MessagingReceiverTest {
 static class Pause extends ConsumerPause {
  boolean paused;Pause(){super(()->{throw new AssertionError("No live container");});}
  @Override public void pause(){paused=true;}
  @Override public boolean isPaused(){return paused;}
 }
 static class Fixture implements AutoCloseable {
  final List<String> calls=new ArrayList<>();boolean failBusiness,failRetention,failAck;
  final Pause pause=new Pause();
  final InboxTxService inbox=new InboxTxService(null,null,null,null,null){@Override public void process(String c,OrderEvent e){calls.add("business");if(failBusiness)throw new IllegalStateException("offline failure");calls.add("committed");}};
  final MessageFailureTxService failures=new MessageFailureTxService(null,null){@Override public void retain(String c,byte[] b,RuntimeException failure){calls.add("retain");if(failRetention)throw new IllegalStateException("offline unavailable DB");calls.add("retentionCommitted");}};
  final Channel channel=(Channel)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Channel.class},(p,m,a)->{
   if(m.getName().equals("basicAck")){calls.add("ack");if(failAck)throw new IOException("lost ACK");return null;}
   if(m.getName().equals("basicNack")){calls.add("nack");assertEquals(false,a[1]);assertEquals(true,a[2]);return null;}
   throw new AssertionError(m.getName());
  });
  final CancelOrderReceiver receiver=new CancelOrderReceiver(inbox,failures,MessagingPublisherTest.CODEC,pause);
  Message message(byte[] b){var p=new MessageProperties();p.setConsumerQueue(OrderRabbitTopology.CANCEL_QUEUE);p.setDeliveryTag(7);return new Message(b,p);}
  Message valid(){return message(MessagingPublisherTest.CODEC.encode(MessagingPublisherTest.CODEC.from(MessagingPublisherTest.row("ORDER_TIMEOUT",MessagingPublisherTest.NOW))));}
  public void close(){pause.close();}
 }
 @Test void ackFollowsSuccessfulBusinessCommit()throws Exception{try(var f=new Fixture()){f.receiver.onMessage(f.valid(),f.channel);assertEquals(List.of("business","committed","ack"),f.calls);}}
 @Test void failedBusinessIsAckedOnlyAfterFailureRetentionCommits()throws Exception{try(var f=new Fixture()){f.failBusiness=true;f.receiver.onMessage(f.valid(),f.channel);assertEquals(List.of("business","retain","retentionCommitted","ack"),f.calls);}}
 @Test void poisonBodyIsRetainedBeforeAck()throws Exception{try(var f=new Fixture()){f.receiver.onMessage(f.message(new byte[]{1,2}),f.channel);assertEquals(List.of("retain","retentionCommitted","ack"),f.calls);}}
 @Test void failedRetentionPausesAndRequeuesWithoutAck()throws Exception{try(var f=new Fixture()){f.failBusiness=true;f.failRetention=true;f.receiver.onMessage(f.valid(),f.channel);assertTrue(f.pause.paused);assertEquals(List.of("business","retain","nack"),f.calls);}}
 @Test void ackFailureEscapesAndDoesNotCreateFakeBusinessFailure()throws Exception{try(var f=new Fixture()){f.failAck=true;assertThrows(IOException.class,()->f.receiver.onMessage(f.valid(),f.channel));assertEquals(List.of("business","committed","ack"),f.calls);}}
 @Test void pausedConsumerDoesNotAttemptMoreBusiness()throws Exception{try(var f=new Fixture()){f.pause.paused=true;f.receiver.onMessage(f.valid(),f.channel);assertEquals(List.of("nack"),f.calls);}}
}

