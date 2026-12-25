package com.yuan.malladmin.export;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.InputStream;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;
class ExportServiceTest {
 @TempDir Path root;
 @Test void onlyOwnerMayReadCancelOrDownload()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.access.owner=2;String id=h.store.job.id();assertEquals(404,assertThrows(ExportException.class,()->h.service.status(id)).status());assertEquals(404,assertThrows(ExportException.class,()->h.service.cancel(id)).status());assertEquals(404,assertThrows(ExportException.class,()->h.service.download(id)).status());}}
 @Test void downloadRechecksCurrentPermission()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);h.access.allowed=false;assertEquals(403,assertThrows(ExportException.class,()->h.service.download(h.store.job.id())).status());}}
 @Test void incompleteJobCannotBeDownloaded()throws Exception{try(var h=new ExportTestSupport.Harness(root)){assertEquals(409,assertThrows(ExportException.class,()->h.service.download(h.store.job.id())).status());}}
 @Test void expiredSuccessIsNeverDownloadable()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);var j=h.store.job;h.store.job=ExportTestSupport.replace(j,"SUCCESS",false,j.rowsWritten(),j.fileName(),j.fileSize(),j.sha256(),null,j.token(),true);assertEquals("EXPIRED",h.service.status(j.id()).state());assertEquals(410,assertThrows(ExportException.class,()->h.service.download(j.id())).status());h.scheduler.cleanup();assertFalse(Files.exists(h.files.path(j.fileName())));}}
 @Test void damagedArtifactFailsClosed()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);Files.writeString(h.files.path(h.store.job.fileName()),"tampered");assertEquals(503,assertThrows(ExportException.class,()->h.service.download(h.store.job.id())).status());}}
 @Test void closingDownloadReleasesBoundedSlots()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);var streams=new ArrayList<InputStream>();try{for(int n=0;n<4;n++)streams.add(h.service.download(h.store.job.id()).input());assertEquals(503,assertThrows(ExportException.class,()->h.service.download(h.store.job.id())).status());streams.remove(0).close();try(var in=h.service.download(h.store.job.id()).input()){assertTrue(in.read()>=0);}}finally{for(var in:streams)in.close();}}}
 @Test void cancelledNewTaskIsIdempotent()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var j=h.store.job;h.store.job=ExportTestSupport.replace(j,"NEW",false,0,null,null,null,null,j.token(),false);assertEquals("CANCELLED",h.service.cancel(j.id()).state());assertEquals("CANCELLED",h.service.cancel(j.id()).state());}}
 @Test void statusDoesNotExposeFilterTokenOrFilesystemPath()throws Exception{try(var h=new ExportTestSupport.Harness(root)){String text=new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(h.service.status(h.store.job.id()));assertFalse(text.contains(h.store.job.token()));assertFalse(text.contains("fileName"));assertFalse(text.contains("filterJson"));}}
}
