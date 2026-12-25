package com.yuan.mallsearch;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Repository;
import org.springframework.transaction.*;import org.springframework.transaction.support.*;
import java.util.*;
@Repository
public class SearchWorkDao {
 public record Task(long id,long requested,String token,int attempts){}
 public record Publication(long id,ProductChange event,String token,int attempts,String traceId){
  public Publication(long id,ProductChange event,String token,int attempts){this(id,event,token,attempts,null);}
 }
 private final JdbcTemplate db;private final TransactionTemplate tx;
 public SearchWorkDao(JdbcTemplate db,PlatformTransactionManager manager){this.db=db;tx=new TransactionTemplate(manager);}
 private void outside(){if(TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("No outer transaction allowed");}
 public boolean open(){return "OPEN".equals(db.queryForObject("SELECT mode FROM search_write_gate WHERE id=1",String.class));}
 private void offerSql(long id,long version){
  db.update("INSERT INTO search_projection_task(product_id,requested_version,state,next_attempt_at) VALUES(?,?,'NEW',UTC_TIMESTAMP(3)) ON DUPLICATE KEY UPDATE state=IF(VALUES(requested_version)>requested_version AND state<>'PROCESSING','NEW',state),attempts=IF(VALUES(requested_version)>requested_version,0,attempts),next_attempt_at=IF(VALUES(requested_version)>requested_version,UTC_TIMESTAMP(3),next_attempt_at),requested_version=GREATEST(requested_version,VALUES(requested_version))",id,version);
 }
 public void receive(ProductChange e){outside();tx.executeWithoutResult(s->{
  db.update("INSERT INTO search_inbox VALUES(?,?,?,?,UTC_TIMESTAMP(3)) ON DUPLICATE KEY UPDATE event_id=search_inbox.event_id",e.eventId(),e.productId(),e.version(),e.hash());
  String hash=db.queryForObject("SELECT payload_hash FROM search_inbox WHERE event_id=? FOR UPDATE",String.class,e.eventId());
  if(!e.hash().equals(hash))throw new IllegalArgumentException("Conflicting event identity");
  offerSql(e.productId(),e.version());
 });}
 public void reconcile(long id,long version){outside();tx.executeWithoutResult(s->offerSql(id,version));}
 public Task claim(){outside();return tx.execute(s->{
  var rows=db.query("SELECT product_id,requested_version,attempts FROM search_projection_task WHERE (state IN ('NEW','RETRY') AND next_attempt_at<=UTC_TIMESTAMP(3)) OR (state='PROCESSING' AND lease_until<=UTC_TIMESTAMP(3)) ORDER BY next_attempt_at,product_id LIMIT 1 FOR UPDATE SKIP LOCKED",
   (r,n)->new Task(r.getLong(1),r.getLong(2),null,r.getInt(3)));
  if(rows.isEmpty())return null;var r=rows.get(0);
  if(r.attempts()>=10){db.update("UPDATE search_projection_task SET state='DEAD',last_error='retry limit' WHERE product_id=?",r.id());return null;}
  String token=UUID.randomUUID().toString();db.update("UPDATE search_projection_task SET state='PROCESSING',token=?,attempts=attempts+1,lease_until=DATE_ADD(UTC_TIMESTAMP(3),INTERVAL 60 SECOND) WHERE product_id=?",token,r.id());
  return new Task(r.id(),r.requested(),token,r.attempts()+1);
 });}
 public boolean finish(Task t,Long applied,RuntimeException error){outside();return tx.execute(s->{
  if(error==null)return db.update("UPDATE search_projection_task SET applied_version=GREATEST(applied_version,?),state=IF(requested_version<=?,'DONE','NEW'),lease_until=NULL,last_error=NULL,next_attempt_at=UTC_TIMESTAMP(3) WHERE product_id=? AND state='PROCESSING' AND token=?",applied,applied,t.id(),t.token())==1;
  return db.update("UPDATE search_projection_task SET state=IF(attempts>=10,'DEAD','RETRY'),lease_until=NULL,last_error=?,next_attempt_at=DATE_ADD(UTC_TIMESTAMP(3),INTERVAL ? SECOND) WHERE product_id=? AND state='PROCESSING' AND token=?",error.getClass().getSimpleName(),Math.min(300,1<<Math.min(t.attempts(),8)),t.id(),t.token())==1;
 });}
 public Publication claimPublication(){outside();return tx.execute(s->{
  var rows=db.query("SELECT id,event_id,aggregate_id,aggregate_version,attempts,trace_id FROM outbox_event WHERE producer='mall-admin' AND aggregate_type='PRODUCT' AND event_type='PRODUCT_CHANGED' AND ((state IN ('NEW','RETRY') AND next_attempt_at<=UTC_TIMESTAMP(3)) OR (state='PROCESSING' AND lease_until<=UTC_TIMESTAMP(3))) ORDER BY next_attempt_at,id LIMIT 1 FOR UPDATE SKIP LOCKED",
   (r,n)->new Publication(r.getLong(1),new ProductChange(r.getString(2),r.getLong(3),r.getLong(4)),null,r.getInt(5),r.getString(6)));
  if(rows.isEmpty())return null;var r=rows.get(0);
  if(r.attempts()>=10){db.update("UPDATE outbox_event SET state='DEAD',last_error='search publish limit' WHERE id=?",r.id());return null;}
  String token=UUID.randomUUID().toString();db.update("UPDATE outbox_event SET state='PROCESSING',attempts=attempts+1,publish_attempt_id=?,lease_owner=?,lease_until=DATE_ADD(UTC_TIMESTAMP(3),INTERVAL 60 SECOND),updated_at=UTC_TIMESTAMP(3) WHERE id=?",token,token,r.id());
  return new Publication(r.id(),r.event(),token,r.attempts()+1,r.traceId());
 });}
 public void publicationResult(Publication p,boolean ok){outside();tx.executeWithoutResult(s->db.update("UPDATE outbox_event SET state=?,lease_until=NULL,lease_owner=NULL,last_error=?,next_attempt_at=DATE_ADD(UTC_TIMESTAMP(3),INTERVAL ? SECOND),updated_at=UTC_TIMESTAMP(3) WHERE id=? AND state='PROCESSING' AND publish_attempt_id=?",ok?"SENT":p.attempts()>=10?"DEAD":"RETRY",ok?null:"publish failed or unknown",Math.min(300,1<<Math.min(p.attempts(),8)),p.id(),p.token()));}
 public void poison(byte[] body,String hash){outside();tx.executeWithoutResult(s->db.update("INSERT INTO search_message_failure VALUES(?,?,'INVALID',UTC_TIMESTAMP(3)) ON DUPLICATE KEY UPDATE failure_key=failure_key",hash,body));}
 public String maintenance(){
  outside();String owner=UUID.randomUUID().toString();
  return tx.execute(s->{String mode=db.queryForObject("SELECT mode FROM search_write_gate WHERE id=1 FOR UPDATE",String.class);if(!"OPEN".equals(mode))throw new SearchFailure("Maintenance already active");
   db.update("UPDATE search_write_gate SET mode='MAINTENANCE',owner=? WHERE id=1",owner);return owner;});
 }
 public void release(String owner){outside();tx.executeWithoutResult(s->db.update("UPDATE search_write_gate SET mode='OPEN',owner=NULL WHERE id=1 AND mode='MAINTENANCE' AND owner=?",owner));}
 public long outstanding(){return Objects.requireNonNull(db.queryForObject("SELECT (SELECT COUNT(*) FROM outbox_event WHERE producer='mall-admin' AND event_type='PRODUCT_CHANGED' AND state<>'SENT')+(SELECT COUNT(*) FROM search_projection_task WHERE state<>'DONE')",Long.class));}
 public void replay(long id){outside();tx.executeWithoutResult(s->db.update("UPDATE search_projection_task SET state='NEW',attempts=0,next_attempt_at=UTC_TIMESTAMP(3) WHERE product_id=? AND state='DEAD'",id));}
 public void replayPublication(long id){outside();tx.executeWithoutResult(s->db.update("UPDATE outbox_event SET state='NEW',attempts=0,next_attempt_at=UTC_TIMESTAMP(3),lease_until=NULL,publish_attempt_id=NULL,lease_owner=NULL WHERE id=? AND producer='mall-admin' AND aggregate_type='PRODUCT' AND event_type='PRODUCT_CHANGED' AND state='DEAD'",id));}
}

