package com.yuan.mallportal.messaging;
import java.time.Clock;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class OutboxClaimService {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(OutboxClaimService.class);
 private final MessagingDao dao;private final Clock clock;
 public OutboxClaimService(MessagingDao dao,Clock clock){this.dao=dao;this.clock=clock;}
 @Transactional(rollbackFor=Exception.class)
 public OutboxMessage claim(){
  var now=MessageTimes.now(clock);var row=dao.nextOutbox(now);if(row==null)return null;
  if(row.attempts()>=10){MessageTimes.one(dao.deadOutbox(row.id(),now));log.error("outboxDead event={} retry limit",row.eventId());return null;}
  var token=UUID.randomUUID().toString();
  MessageTimes.one(dao.claimOutbox(row.id(),token,now,now.plusSeconds(60)));
  return new OutboxMessage(row.id(),row.eventId(),row.aggregateId(),row.aggregateVersion(),row.eventType(),row.payload(),row.attempts()+1,row.createdAt(),row.orderExpireAt(),token,row.traceId());
 }
 @Transactional(rollbackFor=Exception.class)
 public boolean finish(OutboxMessage row,boolean accepted,String error,boolean permanent){
  var now=MessageTimes.now(clock);
  String state=accepted?"SENT":permanent||row.attempts()>=10?"DEAD":"RETRY";
  return dao.finishOutbox(row.id(),row.attemptId(),state,MessageTimes.retry(now,row.attempts()),error)==1;
 }
 @Transactional(rollbackFor=Exception.class)
 public boolean replayDead(long id){return dao.replayOutbox(id,MessageTimes.now(clock))==1;}
 /** Operator-only recovery after a confirmed broker loss; no automatic or HTTP caller. */
 @Transactional(rollbackFor=Exception.class)
 public boolean replayConfirmed(long id){boolean changed=dao.replayConfirmed(id,MessageTimes.now(clock))==1;if(changed)log.warn("operatorReplayedConfirmedOutbox id={}",id);return changed;}
}

