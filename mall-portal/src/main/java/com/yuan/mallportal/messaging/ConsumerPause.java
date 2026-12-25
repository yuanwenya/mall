package com.yuan.mallportal.messaging;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
/** Stop from another thread: stopping synchronously on the listener thread can wait on itself. */
public class ConsumerPause implements AutoCloseable {
 private static final Logger log=LoggerFactory.getLogger(ConsumerPause.class);
 private final AtomicBoolean paused=new AtomicBoolean();
 private final Supplier<SimpleMessageListenerContainer> container;
 private final ExecutorService control=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"order-consumer-pause");t.setDaemon(true);return t;});
 public ConsumerPause(Supplier<SimpleMessageListenerContainer> c){container=c;}
 public void pause(){if(paused.compareAndSet(false,true)){log.error("orderConsumerPaused: failure evidence could not be persisted; repair dependency then restart listener/application");control.execute(()->container.get().stop());}}
 public boolean isPaused(){return paused.get();}
 public void close(){control.shutdownNow();}
}

