package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;import org.springframework.amqp.rabbit.connection.CorrelationData;
import static org.junit.jupiter.api.Assertions.*;
class ProductRelayTest {
 static class Work extends SearchWorkDao{
  Publication row=new Publication(1,new ProductChange("event_0001",1,2),"attempt",1);Boolean ok;
  Work(){super(null,null);}
  public Publication claimPublication(){var r=row;row=null;return r;}public void publicationResult(Publication p,boolean accepted){ok=accepted;}
 }
 static class Rabbit extends RabbitTemplate{
  String mode="ACK";
  @Override public void send(String x,String key,Message body,CorrelationData c){
   assertEquals("mall.product.direct",x);assertEquals("mall.product.changed",key);assertEquals(MessageDeliveryMode.PERSISTENT,body.getMessageProperties().getDeliveryMode());
   if(mode.equals("RETURN"))c.setReturned(new ReturnedMessage(body,312,"NO_ROUTE",x,key));
   if(mode.equals("UNKNOWN"))c.getFuture().completeExceptionally(new IllegalStateException());else c.getFuture().complete(new CorrelationData.Confirm(!mode.equals("NACK"),null));
  }
 }
 @Test void confirmAckMarksSent(){var w=new Work();new ProductEventRelay(w,new Rabbit(),IndexRepositoryTest.JSON).dispatchBatch();assertEquals(true,w.ok);}
 @Test void durableTraceIsCopiedToMessageHeaderAndMdcIsRestored(){
  var trace="a".repeat(32);var w=new Work();w.row=new SearchWorkDao.Publication(1,new ProductChange("event_0001",1,2),"attempt",1,trace);
  org.slf4j.MDC.put("traceId","outer");
  try{
   var rabbit=new Rabbit(){@Override public void send(String x,String key,Message body,CorrelationData c){
    assertEquals(trace,body.getMessageProperties().getHeader("X-Trace-Id"));assertEquals(trace,org.slf4j.MDC.get("traceId"));super.send(x,key,body,c);
   }};
   new ProductEventRelay(w,rabbit,IndexRepositoryTest.JSON).dispatchBatch();
   assertEquals("outer",org.slf4j.MDC.get("traceId"));
  }finally{org.slf4j.MDC.clear();}
 }
 @Test void returnEvenWithAckDoesNotMarkSent(){var w=new Work();var r=new Rabbit();r.mode="RETURN";new ProductEventRelay(w,r,IndexRepositoryTest.JSON).dispatchBatch();assertEquals(false,w.ok);}
 @Test void unknownAndNackAreRetriable(){for(String mode:new String[]{"UNKNOWN","NACK"}){var w=new Work();var r=new Rabbit();r.mode=mode;new ProductEventRelay(w,r,IndexRepositoryTest.JSON).dispatchBatch();assertEquals(false,w.ok);}}
}

