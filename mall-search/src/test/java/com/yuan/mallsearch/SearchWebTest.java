package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SearchWebTest {
 @Test void mvcBindsRecordAndReturnsPageWithTrace()throws Exception{
  var t=new IndexRepositoryTest.Transport();t.reply=IndexRepositoryTest.JSON.valueToTree(Map.of("hits",Map.of("total",Map.of("value",1,"relation","eq"),"hits",List.of(Map.of("_source",IndexRepositoryTest.doc())))));
  var service=new ProductSearchService(new ProductIndexRepository(t),IndexRepositoryTest.JSON);
  var mvc=MockMvcBuilders.standaloneSetup(new SearchController(service)).setControllerAdvice(new SearchController.Errors()).addFilters(new SearchTraceFilter()).build();
  var r=mvc.perform(MockMvcRequestBuilders.get("/products/search").param("keyword","手机").param("minPrice","1").param("pageSize","5")).andReturn().getResponse();
  assertEquals(200,r.getStatus());var n=IndexRepositoryTest.JSON.readTree(r.getContentAsByteArray());assertEquals(1,n.path("total").asInt());assertEquals(5,n.path("pageSize").asInt());assertNotNull(r.getHeader("X-Trace-Id"));
 }
 @Test void badRangeIs400AndDependencyErrorIs503()throws Exception{
  var t=new IndexRepositoryTest.Transport();var service=new ProductSearchService(new ProductIndexRepository(t),IndexRepositoryTest.JSON);
  var mvc=MockMvcBuilders.standaloneSetup(new SearchController(service)).setControllerAdvice(new SearchController.Errors()).addFilters(new SearchTraceFilter()).build();
  assertEquals(400,mvc.perform(MockMvcRequestBuilders.get("/products/search").param("minPrice","100").param("maxPrice","1")).andReturn().getResponse().getStatus());
  t.status=503;assertEquals(503,mvc.perform(MockMvcRequestBuilders.get("/products/search")).andReturn().getResponse().getStatus());
 }
 @Test void facetDtoIncludesIdsAndNames(){
  var t=new IndexRepositoryTest.Transport();t.reply=IndexRepositoryTest.JSON.valueToTree(Map.of("aggregations",Map.of("brands",Map.of("buckets",List.of(Map.of("key",1,"names",Map.of("buckets",List.of(Map.of("key","品牌")))))))));
  var result=new ProductSearchService(new ProductIndexRepository(t),IndexRepositoryTest.JSON).aggregate(new ProductQuery(null,null,null,null,null,null,null,null,null));assertEquals(1,result.brands().get(0).id());assertEquals("品牌",result.brands().get(0).name());
 }
}

