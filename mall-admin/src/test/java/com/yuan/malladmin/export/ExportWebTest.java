package com.yuan.malladmin.export;
import com.yuan.malladmin.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
class ExportWebTest {
 @TempDir Path root;
 @Test void postReturns202AndTaskId()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var mvc=MockMvcBuilders.standaloneSetup(new ExportController(h.service)).setControllerAdvice(new ExportController.Errors(),new GlobalExceptionHandler()).build();var r=mvc.perform(post("/exports/products").contentType("application/json").content("{\"keyword\":\" phone \"}")).andReturn().getResponse();assertEquals(202,r.getStatus());assertTrue(r.getContentAsString().contains(h.store.job.id()));}}
 @Test void invalidFilterIs400()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var mvc=MockMvcBuilders.standaloneSetup(new ExportController(h.service)).setControllerAdvice(new ExportController.Errors(),new GlobalExceptionHandler()).build();assertEquals(400,mvc.perform(post("/exports/products").contentType("application/json").content("{\"minPrice\":1000,\"maxPrice\":100}")).andReturn().getResponse().getStatus());}}
 @Test void downloadHasAttachmentNoStoreAndCorrectContent()throws Exception{try(var h=new ExportTestSupport.Harness(root)){h.worker.run(h.store.job,()->null);var mvc=MockMvcBuilders.standaloneSetup(new ExportController(h.service)).setControllerAdvice(new ExportController.Errors()).build();var r=mvc.perform(get("/exports/"+h.store.job.id()+"/file")).andReturn().getResponse();assertEquals(200,r.getStatus());assertEquals("no-store",r.getHeader("Cache-Control"));assertTrue(r.getHeader("Content-Disposition").contains("attachment"));assertTrue(r.getContentAsByteArray().length>20);}}
 @Test void headCannotLeakDownloadStreamSlots()throws Exception{try(var h=new ExportTestSupport.Harness(root)){var mvc=MockMvcBuilders.standaloneSetup(new ExportController(h.service)).setControllerAdvice(new ExportController.Errors()).build();assertEquals(405,mvc.perform(head("/exports/"+h.store.job.id()+"/file")).andReturn().getResponse().getStatus());}}
}
