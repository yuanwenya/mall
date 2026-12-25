package com.yuan.mallportal.messaging;
import java.time.*;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
public class MessageFailureTxService {
 private static final Logger log=LoggerFactory.getLogger(MessageFailureTxService.class);
 private final MessagingDao dao;private final Clock clock;
 public MessageFailureTxService(MessagingDao d,Clock c){dao=d;clock=c;}
 @Transactional(rollbackFor=Exception.class)
 public void retain(String consumer,byte[] body,RuntimeException failure){
  if(body==null||body.length>16777215)throw new IllegalArgumentException("Cannot retain oversized raw message");
  var now=MessageTimes.now(clock);var key=EventCodec.failureKey(consumer,body);
  boolean poison=failure instanceof InvalidOrderEventException;
  var next=failure instanceof EarlyOrderEventException early?early.retryAt():MessageTimes.retry(now,1);
  int n=dao.saveFailure(key,consumer,body,poison?"DEAD":"RETRY",next,failure.getClass().getSimpleName(),now);
  if(n<0)throw new IllegalStateException("Cannot retain message");
  if(poison)log.error("messageDead key={} type={}",key,failure.getClass().getSimpleName());
 }
 @Transactional(rollbackFor=Exception.class)
 public FailedMessage claim(){
  var now=MessageTimes.now(clock);var row=dao.nextFailure(now);if(row==null)return null;
  if(row.attempts()>=10){MessageTimes.one(dao.deadFailure(row.key(),now));log.error("messageDead key={} retry limit",row.key());return null;}
  var token=UUID.randomUUID().toString();
  MessageTimes.one(dao.claimFailure(row.key(),token,now,now.plusSeconds(60)));
  return new FailedMessage(row.key(),row.consumer(),row.body(),row.attempts()+1,token);
 }
 @Transactional(rollbackFor=Exception.class)
 public boolean finish(FailedMessage row,RuntimeException failure){
  var now=MessageTimes.now(clock);
  String state=failure==null?"DONE":failure instanceof InvalidOrderEventException||row.attempts()>=10?"DEAD":"RETRY";
  var next=failure instanceof EarlyOrderEventException early?early.retryAt():MessageTimes.retry(now,row.attempts());
  boolean updated=dao.finishFailure(row.key(),row.token(),state,next,failure==null?"":failure.getClass().getSimpleName(),now)==1;
  if(updated&&"DEAD".equals(state))log.error("messageDead key={} attempts={}",row.key(),row.attempts());
  return updated;
 }
 @Transactional(rollbackFor=Exception.class)
 public boolean replayDead(String key){return dao.replayFailure(key,MessageTimes.now(clock))==1;}
}

