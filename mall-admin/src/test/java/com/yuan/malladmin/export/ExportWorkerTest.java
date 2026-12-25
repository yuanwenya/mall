package com.yuan.malladmin.export;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ExportWorkerTest {
 @Test void partialFileIsClosedAndRemovedBeforeCancellationIsReported()throws Exception{
  try(var h=new ExportTestSupport.Harness(root)){
   var job=h.store.job;
   h.store.onPage=()->h.store.cancel(job.id(),1);
   h.store.onStop=()->assertFalse(Files.exists(h.files.path(h.files.base(job)+".part")));
   h.worker.run(job,()->null);
   assertEquals("CANCELLED",h.store.job.state());
  }
 }
 @TempDir Path root;
 @Test void multiplePagesProduceVerifiedUtf8File()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);assertEquals("SUCCESS",h.store.job.state());assertEquals(3,h.store.job.rowsWritten());assertEquals(2,h.store.progresses);try(var in=h.files.openVerified(h.store.job)){String text=new String(in.readAllBytes(),StandardCharsets.UTF_8);assertTrue(text.startsWith("\uFEFFid,"));assertTrue(text.contains("学习手机"));}assertEquals(1,h.metrics.succeeded.sum());}}
 @Test void noRowsStillPublishesHeader()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.store.data=List.of();h.worker.run(h.store.job,()->null);assertEquals("SUCCESS",h.store.job.state());assertEquals(0,h.store.job.rowsWritten());}}
 @Test void cancellationCleansTemporaryFileAfterExit()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var j=h.store.job;h.store.cancel(j.id(),1);h.worker.run(j,()->null);assertEquals("CANCELLED",h.store.job.state());assertFalse(Files.exists(h.files.path(h.files.base(j)+".part")));}}
 @Test void permissionRevocationStopsBackgroundRead()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.access.allowed=false;h.worker.run(h.store.job,()->null);assertEquals("FAILED",h.store.job.state());assertEquals("ACCESS_REVOKED",h.store.job.errorCode());}}
 @Test void cancellationDuringBatchCannotPublishSuccess()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.store.onPage=()->h.store.cancel(h.store.job.id(),1);h.worker.run(h.store.job,()->null);assertEquals("CANCELLED",h.store.job.state());assertNull(h.store.job.fileName());}}
 @Test void staleAttemptCannotCompleteNewAttempt()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var old=h.store.job;h.store.loseAtComplete=true;h.worker.run(old,()->null);assertEquals("RUNNING",h.store.job.state());assertNotEquals(old.token(),h.store.job.token());h.files.sweepJob(old.id(),c->h.store.keep(c.jobId(),c.token(),c.name()));assertFalse(Files.exists(h.files.path(h.files.base(old)+".csv")));}}
 @Test void lostCommitResponseDoesNotDeleteSuccessfulArtifact()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.store.unknownAfterCommit=true;h.worker.run(h.store.job,()->null);assertEquals("SUCCESS",h.store.job.state());assertTrue(Files.exists(h.files.path(h.store.job.fileName())));h.scheduler.cleanup();assertTrue(Files.exists(h.files.path(h.store.job.fileName())));}}
 @Test void rowLimitFailsAndRemovesPartialOutput()throws Exception{var s=ExportTestSupport.settings(root);var small=new ExportSettings(1,1,1,2,1,s.maxBytes(),30,60,3600,3,50,3,root);try(var h=new ExportTestSupport.Harness(small)){h.worker.run(h.store.job,()->null);assertEquals("FAILED",h.store.job.state());assertEquals("ROW_LIMIT",h.store.job.errorCode());}}
 @Test void byteLimitPreventsPublishingOversizedFile()throws Exception{var small=new ExportSettings(1,1,1,2,100,1024,30,60,3600,3,50,3,root);try(var h=new ExportTestSupport.Harness(small)){h.store.data=List.of(ExportTestSupport.row(1,"x".repeat(2000)));h.worker.run(h.store.job,()->null);assertEquals("FAILED",h.store.job.state());assertNull(h.store.job.fileName());}}
 @Test void atomicMoveFailureCannotMakeFileDownloadable()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var fs=new ExportFileStore(root,1024*1024){protected void atomicMove(Path a,Path b)throws java.io.IOException{throw new AtomicMoveNotSupportedException(a.toString(),b.toString(),"fake filesystem");}};var w=new ExportWorker(h.store,fs,h.settings,h.access,new com.fasterxml.jackson.databind.ObjectMapper(),h.metrics,ExportTestSupport.CLOCK);w.run(h.store.job,()->null);assertEquals("FAILED",h.store.job.state());assertNull(h.store.job.fileName());}}
}
