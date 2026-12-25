package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.ObjectMapper;import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.scheduling.annotation.Scheduled;import java.util.concurrent.TimeUnit;import org.slf4j.*;
public class ProductEventRelay {
 private static final Logger log=LoggerFactory.getLogger(ProductEventRelay.class);
 private final SearchWorkDao work;private final RabbitTemplate rabbit;private final ObjectMapper json;
 public ProductEventRelay(SearchWorkDao w,RabbitTemplate r,ObjectMapper j){work=w;rabbit=r;json=j;}
 @Scheduled(fixedDelayString="${mall.search.publish-delay-ms:1000}",initialDelay=10000)
 public void dispatchBatch(){
  for(int n=0;n<20;n++){var row=work.claimPublication();if(row==null)return;
   try(var scope=com.yuan.mallsearch.deployment.TraceScope.open(row.traceId())){boolean ok=false;
   try{var p=new MessageProperties();p.setMessageId(row.event().eventId());p.setContentType(MessageProperties.CONTENT_TYPE_JSON);p.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
    if(com.yuan.mallsearch.deployment.TraceScope.current()!=null)p.setHeader("X-Trace-Id",com.yuan.mallsearch.deployment.TraceScope.current());
    log.info("productPublish eventId={} productId={}",row.event().eventId(),row.event().productId());
    var correlation=new CorrelationData(row.token());rabbit.send("mall.product.direct","mall.product.changed",new Message(json.writeValueAsBytes(row.event().wire()),p),correlation);
    var ack=correlation.getFuture().get(5,TimeUnit.SECONDS);ok=ack.isAck()&&correlation.getReturned()==null;
   }catch(InterruptedException e){Thread.currentThread().interrupt();}
   catch(Exception failure){log.warn("productPublish event={} type={}",row.event().eventId(),failure.getClass().getSimpleName());}
   work.publicationResult(row,ok);if(!ok&&row.attempts()>=10)log.error("productPublish DEAD event={}",row.event().eventId());if(Thread.currentThread().isInterrupted())return;
   }
  }
 }
}

