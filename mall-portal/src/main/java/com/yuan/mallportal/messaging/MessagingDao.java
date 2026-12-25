package com.yuan.mallportal.messaging;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Param;
public interface MessagingDao {
 OutboxMessage nextOutbox(@Param("now") LocalDateTime now);
 int claimOutbox(@Param("id") long id,@Param("token") String token,@Param("now") LocalDateTime now,@Param("lease") LocalDateTime lease);
 int finishOutbox(@Param("id") long id,@Param("token") String token,@Param("state") String state,@Param("next") LocalDateTime next,@Param("error") String error);
 int deadOutbox(@Param("id") long id,@Param("now") LocalDateTime now);
 int receive(@Param("consumer") String consumer,@Param("id") String id,@Param("hash") String hash,@Param("payload") String payload,@Param("now") LocalDateTime now);
 InboxReceipt lockReceipt(@Param("consumer") String consumer,@Param("id") String id);
 int completeReceipt(@Param("consumer") String consumer,@Param("id") String id,@Param("now") LocalDateTime now);
 int saveFailure(@Param("key") String key,@Param("consumer") String consumer,@Param("body") byte[] body,@Param("state") String state,@Param("next") LocalDateTime next,@Param("error") String error,@Param("now") LocalDateTime now);
 FailedMessage nextFailure(@Param("now") LocalDateTime now);
 int claimFailure(@Param("key") String key,@Param("token") String token,@Param("now") LocalDateTime now,@Param("lease") LocalDateTime lease);
 int finishFailure(@Param("key") String key,@Param("token") String token,@Param("state") String state,@Param("next") LocalDateTime next,@Param("error") String error,@Param("now") LocalDateTime now);
 int deadFailure(@Param("key") String key,@Param("now") LocalDateTime now);
 int replayOutbox(@Param("id") long id,@Param("now") LocalDateTime now);
 int replayConfirmed(@Param("id") long id,@Param("now") LocalDateTime now);
 int replayFailure(@Param("key") String key,@Param("now") LocalDateTime now);
}

