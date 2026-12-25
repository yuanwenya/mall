package com.yuan.mallsearch;
import java.util.*;import org.junit.jupiter.api.Test;import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.*;import org.springframework.transaction.support.*;import static org.junit.jupiter.api.Assertions.*;
class SearchWorkTransactionTest {
 static class Fixture {
  boolean active;int writes,commits,rollbacks;String hash="";int affected=1;String lastSql;Object[] lastArgs;
  final AbstractPlatformTransactionManager manager=new AbstractPlatformTransactionManager(){
   int before;protected Object doGetTransaction(){return new Object();}protected void doBegin(Object o,TransactionDefinition d){active=true;before=writes;}
   protected void doCommit(DefaultTransactionStatus s){commits++;}protected void doRollback(DefaultTransactionStatus s){writes=before;rollbacks++;}
   protected void doCleanupAfterCompletion(Object o){active=false;}
  };
  final JdbcTemplate db=new JdbcTemplate(){
   @Override public int update(String sql,Object...args){assertTrue(active);writes++;lastSql=sql;lastArgs=args;return affected;}
   @Override @SuppressWarnings("unchecked") public <T>T queryForObject(String sql,Class<T> type,Object...args){assertTrue(active);return (T)(sql.contains("SELECT mode")?"OPEN":hash);}
  };
  final SearchWorkDao work=new SearchWorkDao(db,manager);
 }
 @Test void receiveCommitsInboxAndTaskTogether(){var f=new Fixture();var e=new ProductChange("event_0001",1,2);f.hash=e.hash();f.work.receive(e);assertEquals(2,f.writes);assertEquals(1,f.commits);assertFalse(f.active);}
 @Test void conflictingIdentityRollsBackHandoff(){var f=new Fixture();f.hash="different";assertThrows(IllegalArgumentException.class,()->f.work.receive(new ProductChange("event_0001",1,2)));assertEquals(0,f.writes);assertEquals(1,f.rollbacks);}
 @Test void finishingOldTokenReturnsFalse(){var f=new Fixture();f.affected=0;assertFalse(f.work.finish(new SearchWorkDao.Task(1,2,"old",1),2L,null));assertTrue(f.lastSql.contains("AND token=?"));assertEquals("old",f.lastArgs[f.lastArgs.length-1]);}
 @Test void failureResultDoesNotAdvanceAppliedVersion(){var f=new Fixture();f.work.finish(new SearchWorkDao.Task(1,2,"token",1),null,new SearchFailure("offline"));assertTrue(f.lastSql.contains("RETRY"));assertFalse(f.lastSql.contains("applied_version="));}
 @Test void outerTransactionIsRejected(){var f=new Fixture();new TransactionTemplate(f.manager).executeWithoutResult(s->assertThrows(IllegalStateException.class,()->f.work.reconcile(1,2)));}
 @Test void gateReleaseRequiresOriginalOwner(){var f=new Fixture();f.work.release("owner");assertTrue(f.lastSql.contains("owner=?"));assertEquals("owner",f.lastArgs[0]);}
}

