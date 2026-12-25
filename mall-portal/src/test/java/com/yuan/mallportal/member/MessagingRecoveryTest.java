package com.yuan.mallportal.member;
import com.yuan.mallportal.messaging.*;
import com.yuan.mallcartwriteapi.OrderMessagingConfiguration;
import java.lang.reflect.Proxy;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import static org.junit.jupiter.api.Assertions.*;

class MessagingRecoveryTest {
 static class Fixture {
  String state="NEW",token,fs="RETRY",ftoken,error;
  int attempts,fa;boolean due=true,fdue=true;LocalDateTime lease,next;byte[] retained;
  final MessagingDao dao=(MessagingDao)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{MessagingDao.class},(p,m,a)->switch(m.getName()){
   case "nextOutbox" -> due?new OutboxMessage(1,"event_0001",42,0,"ORDER_TIMEOUT","{\"orderId\":42}",attempts,MessagingPublisherTest.NOW.minusMinutes(30),MessagingPublisherTest.NOW,token):null;
   case "claimOutbox" -> {token=(String)a[1];lease=(LocalDateTime)a[3];state="PROCESSING";attempts++;due=false;yield 1;}
   case "finishOutbox" -> {if(!Objects.equals(token,a[1])||!"PROCESSING".equals(state))yield 0;state=(String)a[2];next=(LocalDateTime)a[3];error=(String)a[4];yield 1;}
   case "deadOutbox" -> {state="DEAD";due=false;yield 1;}
   case "replayOutbox" -> {if(!"DEAD".equals(state))yield 0;state="NEW";attempts=0;due=true;yield 1;}
   case "replayConfirmed" -> {if(!"SENT".equals(state))yield 0;state="NEW";attempts=0;due=true;yield 1;}
   case "saveFailure" -> {retained=(byte[])a[2];fs=(String)a[3];next=(LocalDateTime)a[4];yield 1;}
   case "nextFailure" -> fdue?new FailedMessage("key",EventCodec.TIMEOUT,retained,fa,ftoken):null;
   case "claimFailure" -> {ftoken=(String)a[1];fs="PROCESSING";fa++;fdue=false;yield 1;}
   case "finishFailure" -> {if(!Objects.equals(ftoken,a[1])||!"PROCESSING".equals(fs))yield 0;fs=(String)a[2];next=(LocalDateTime)a[3];yield 1;}
   case "deadFailure" -> {fs="DEAD";fdue=false;yield 1;}
   case "replayFailure" -> {if(!"DEAD".equals(fs))yield 0;fs="RETRY";fa=0;fdue=true;yield 1;}
   default -> throw new AssertionError(m.getName());
  });
  final OutboxClaimService claims=new OutboxClaimService(dao,MessagingPublisherTest.CLOCK);
  final MessageFailureTxService failures=new MessageFailureTxService(dao,MessagingPublisherTest.CLOCK);
 }
 @Test void outboxClaimPersistsNewAttemptAndLease(){var f=new Fixture();var r=f.claims.claim();assertEquals(1,r.attempts());assertEquals("event_0001",r.eventId());assertNotNull(r.attemptId());assertEquals(MessagingPublisherTest.NOW.plusSeconds(60),f.lease);}
 @Test void oldConfirmationCannotCompleteANewerClaim(){var f=new Fixture();var old=f.claims.claim();f.due=true;var fresh=f.claims.claim();assertNotEquals(old.attemptId(),fresh.attemptId());assertFalse(f.claims.finish(old,true,null,false));assertEquals("PROCESSING",f.state);assertTrue(f.claims.finish(fresh,true,null,false));assertEquals("SENT",f.state);}
 @Test void nackCreatesBackoffAndTenAttemptsBecomeDead(){var f=new Fixture();var r=f.claims.claim();f.claims.finish(r,false,"BROKER_NACK",false);assertEquals("RETRY",f.state);assertTrue(f.next.isAfter(MessagingPublisherTest.NOW));f.due=true;f.attempts=9;r=f.claims.claim();f.claims.finish(r,false,"UNKNOWN",false);assertEquals("DEAD",f.state);}
 @Test void crashAfterTenthClaimDoesNotPublishAnEleventhTime(){var f=new Fixture();f.attempts=10;assertNull(f.claims.claim());assertEquals("DEAD",f.state);}
 @Test void replayPreservesEventIdAndOnlyAcceptsDead(){var f=new Fixture();assertFalse(f.claims.replayDead(1));f.state="DEAD";assertTrue(f.claims.replayDead(1));var r=f.claims.claim();assertEquals("event_0001",r.eventId());assertEquals(1,r.attempts());}
 @Test void confirmedReplayRequiresOperatorSelectedSentRecordAndPreservesEventId(){var f=new Fixture();assertFalse(f.claims.replayConfirmed(1));f.state="SENT";assertTrue(f.claims.replayConfirmed(1));assertEquals("event_0001",f.claims.claim().eventId());}
 @Test void dispatchUnknownResultIsRetriedAndNoTransactionIsHeld(){var f=new Fixture();var rabbit=new MessagingPublisherTest.Rabbit();rabbit.mode="UNKNOWN";new OutboxDispatchJob(f.claims,new RabbitEventPublisher(rabbit,MessagingPublisherTest.CODEC,MessagingPublisherTest.CLOCK)).dispatchBatch();assertEquals("RETRY",f.state);assertEquals("IllegalStateException",f.error);}
 @Test void poisonIsRetainedDeadAndEarlyMessageRetainsExactDatabaseDueTime(){var f=new Fixture();byte[] raw={1,2,3};f.failures.retain(EventCodec.TIMEOUT,raw,new InvalidOrderEventException());assertEquals("DEAD",f.fs);assertArrayEquals(raw,f.retained);var expiry=MessagingPublisherTest.NOW.plusHours(1);f.failures.retain(EventCodec.TIMEOUT,raw,new EarlyOrderEventException(expiry));assertEquals("RETRY",f.fs);assertEquals(expiry,f.next);}
 @Test void failureRecoveryAlsoFencesOldWorkerToken(){var f=new Fixture();f.retained=new byte[]{1};var old=f.failures.claim();f.fdue=true;var fresh=f.failures.claim();assertFalse(f.failures.finish(old,null));assertEquals("PROCESSING",f.fs);assertTrue(f.failures.finish(fresh,null));assertEquals("DONE",f.fs);}
 @Test void exhaustedFailureIsRetainedForManualReplay(){var f=new Fixture();f.fa=10;assertNull(f.failures.claim());assertEquals("DEAD",f.fs);assertTrue(f.failures.replayDead("key"));assertEquals(0,f.fa);assertEquals("RETRY",f.fs);}
 @Test void retainedFailureReexecutesInboxBeforeMarkingDone(){var f=new Fixture();f.retained=MessagingPublisherTest.CODEC.encode(MessagingPublisherTest.CODEC.from(MessagingPublisherTest.row("ORDER_TIMEOUT",MessagingPublisherTest.NOW)));int[] calls={0};var inbox=new InboxTxService(null,null,null,null,null){@Override public void process(String c,OrderEvent e){calls[0]++;}};new InboxRecoveryJob(f.failures,inbox,MessagingPublisherTest.CODEC).runBatch();assertEquals(1,calls[0]);assertEquals("DONE",f.fs);}
 @Test void messagingIsDisabledWithoutExplicitOptIn(){try(var context=new AnnotationConfigApplicationContext()){context.register(OrderMessagingConfiguration.class);context.refresh();assertTrue(context.getBeansOfType(OutboxDispatchJob.class).isEmpty());assertTrue(context.getBeansOfType(CancelOrderReceiver.class).isEmpty());}}
 @Test void mapperScopesProducerUsesSkipLockedAndFencesCompletion()throws Exception{
  var c=new Configuration();try(var in=getClass().getClassLoader().getResourceAsStream("mapper/MessagingDao.xml")){assertNotNull(in);new XMLMapperBuilder(in,c,"messaging",c.getSqlFragments()).parse();}
  String p="com.yuan.mallportal.messaging.MessagingDao.";
  var sql=c.getMappedStatement(p+"nextOutbox").getBoundSql(Map.of("now",MessagingPublisherTest.NOW)).getSql();
  assertTrue(sql.contains("producer='mall-portal'"));assertTrue(sql.contains("'ORDER_TIMEOUT','ORDER_PAID','ORDER_CANCELLED','REFUND_REQUIRED'"));assertTrue(sql.contains("FOR UPDATE SKIP LOCKED"));assertTrue(sql.contains("lease_until<="));
  assertTrue(c.getMappedStatement(p+"finishOutbox").getBoundSql(Map.of()).getSql().contains("publish_attempt_id=?"));
  assertTrue(c.getMappedStatement(p+"finishFailure").getBoundSql(Map.of()).getSql().contains("claim_token=?"));
  assertTrue(c.getMappedStatement(p+"receive").getBoundSql(Map.of()).getSql().contains("ON DUPLICATE KEY"));
 }
}

