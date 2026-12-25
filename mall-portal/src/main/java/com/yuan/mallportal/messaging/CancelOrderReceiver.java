package com.yuan.mallportal.messaging;
import java.io.IOException;
import java.util.Objects;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Acknowledgement is deliberately outside the business transaction and outside failure retention. */
public class CancelOrderReceiver implements ChannelAwareMessageListener {
 private final InboxTxService inbox;private final MessageFailureTxService failures;private final EventCodec codec;private final ConsumerPause pause;
 public CancelOrderReceiver(InboxTxService i,MessageFailureTxService f,EventCodec c,ConsumerPause p){inbox=i;failures=f;codec=c;pause=p;}
 @Override public void onMessage(Message message,Channel channel)throws IOException{
  try(var scope=com.yuan.mallportal.deployment.TraceScope.open(message.getMessageProperties().getHeaders().get("X-Trace-Id"))) {
  org.slf4j.LoggerFactory.getLogger(getClass()).info("orderMessage eventId={}",message.getMessageProperties().getMessageId());
  if(TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Listener must not own an outer transaction");
  Objects.requireNonNull(channel);
  long tag=message.getMessageProperties().getDeliveryTag();
  if(pause.isPaused()){channel.basicNack(tag,false,true);return;}
  String queue=message.getMessageProperties().getConsumerQueue();
  String consumer=OrderRabbitTopology.CANCEL_QUEUE.equals(queue)?EventCodec.TIMEOUT:OrderRabbitTopology.EVENT_QUEUE.equals(queue)?EventCodec.LIFECYCLE:"unexpected-queue";
  try{
   inbox.process(consumer,codec.decode(message.getBody()));
  }catch(RuntimeException businessFailure){
   try{failures.retain(consumer,message.getBody(),businessFailure);}
   catch(RuntimeException storageFailure){
    pause.pause();channel.basicNack(tag,false,true);return;
   }
  }
  // process() committed, OR retain() committed a recoverable failure, before ACK.
  // ACK IOException must escape: do not mark it as a failed business transaction.
  channel.basicAck(tag,false);
  }
 }
}

