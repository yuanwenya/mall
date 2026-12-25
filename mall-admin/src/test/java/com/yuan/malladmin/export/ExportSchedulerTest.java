package com.yuan.malladmin.export;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class ExportSchedulerTest {
 @Test void cancelledFutureStillReportsUnderlyingFatalError()throws Exception{
  try(var h=new ExportTestSupport.Harness(root)){
   var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
   h.access.onCheck=()->{
    entered.countDown();
    while(release.getCount()>0){try{release.await();}catch(InterruptedException ignored){}}
    throw new AssertionError("fatal error after cancellation");
   };
   try{
    h.scheduler.submit(h.store.job);assertTrue(entered.await(5,TimeUnit.SECONDS));
    h.store.cancel(h.store.job.id(),1);h.scheduler.cancelLocal(h.store.job.id());
    release.countDown();
    ExportTestSupport.until(()->h.metrics.futureErrors.sum()==1&&h.scheduler.metrics().get("trackedAttempts")==0);
    assertEquals("FAILED",h.store.job.state());
    assertEquals("UNCAUGHT_TASK_ERROR",h.store.job.errorCode());
   }finally{release.countDown();}
  }
 }
 @TempDir Path root;
 @Test void fullPoolRejectsAndReturnsClaimToNew()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var entered=new CountDownLatch(1);var release=new CountDownLatch(1);try{h.pool.execute(()->{entered.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(entered.await(5,TimeUnit.SECONDS));h.pool.execute(()->{});h.scheduler.submit(h.store.job);assertEquals(1,h.metrics.rejected.sum());assertEquals(1,h.store.releases);assertEquals("NEW",h.store.job.state());assertEquals(0,h.scheduler.metrics().get("trackedAttempts"));}finally{release.countDown();}}}
 @Test void cancellationDoesNotPublishTerminalStateBeforeWorkerExits()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var entered=new CountDownLatch(1);var release=new CountDownLatch(1);h.access.onCheck=()->{entered.countDown();boolean interrupted=false;while(release.getCount()>0){try{release.await();}catch(InterruptedException e){interrupted=true;}}if(interrupted)Thread.currentThread().interrupt();};try{h.scheduler.submit(h.store.job);assertTrue(entered.await(5,TimeUnit.SECONDS));h.store.cancel(h.store.job.id(),1);h.scheduler.cancelLocal(h.store.job.id());assertEquals("RUNNING",h.store.job.state());assertEquals(1,h.scheduler.metrics().get("trackedAttempts"));release.countDown();ExportTestSupport.until(()->"CANCELLED".equals(h.store.job.state())&&h.scheduler.metrics().get("trackedAttempts")==0);}finally{release.countDown();}}}
 @Test void unhandledFutureFailureIsObserved()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.access.onCheck=()->{throw new AssertionError("fake fatal task error");};h.scheduler.submit(h.store.job);ExportTestSupport.until(()->h.metrics.futureErrors.sum()==1&&h.scheduler.metrics().get("trackedAttempts")==0);assertEquals("FAILED",h.store.job.state());assertEquals("UNCAUGHT_TASK_ERROR",h.store.job.errorCode());}}
 @Test void queuedCancellationIsSettledWhenWrapperRuns()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var entered=new CountDownLatch(1);var release=new CountDownLatch(1);try{h.pool.execute(()->{entered.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(entered.await(5,TimeUnit.SECONDS));h.scheduler.submit(h.store.job);h.store.cancel(h.store.job.id(),1);h.scheduler.cancelLocal(h.store.job.id());assertEquals("RUNNING",h.store.job.state());release.countDown();ExportTestSupport.until(()->"CANCELLED".equals(h.store.job.state()));assertEquals(0,h.metrics.started.sum());}finally{release.countDown();}}}
 @Test void deadlineMonitorRequestsInterruptThenWorkerReportsFailure()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var entered=new CountDownLatch(1);var release=new CountDownLatch(1);h.access.onCheck=()->{entered.countDown();while(release.getCount()>0){try{release.await();}catch(InterruptedException ignored){}}};try{h.scheduler.submit(h.store.job);assertTrue(entered.await(5,TimeUnit.SECONDS));var j=h.store.job;h.store.job=new ExportJob(j.id(),j.ownerId(),j.filterJson(),j.traceId(),j.state(),j.attempts(),j.token(),j.upperId(),j.lastId(),j.rowsWritten(),false,LocalDateTime.now(ExportTestSupport.CLOCK).minusSeconds(1),j.leaseUntil(),j.expiresAt(),null,null,null,null,false);h.scheduler.maintain();assertEquals("RUNNING",h.store.job.state());release.countDown();ExportTestSupport.until(()->"FAILED".equals(h.store.job.state()));assertEquals("TIMED_OUT",h.store.job.errorCode());}finally{release.countDown();}}}
}
