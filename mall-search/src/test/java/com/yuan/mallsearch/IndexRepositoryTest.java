package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.*;import org.junit.jupiter.api.Test;import java.math.BigDecimal;import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class IndexRepositoryTest {
 static final ObjectMapper JSON=new ObjectMapper();
 static EsProductDocument doc(){return new EsProductDocument(1,4,true,"手机",1L,"品牌",2,"分类",BigDecimal.TEN,List.of());}
 static class Transport extends ElasticTransport {
  String method,path;Object body;int status=200;JsonNode reply=JSON.createObjectNode();
  Transport(){super("http://127.0.0.1:1","",JSON);}
  @Override public Reply request(String m,String p,Object b){method=m;path=p;body=b;return new Reply(status,reply);}
 }
 @Test void externalVersionAndAliasRequirementAreExplicit(){var t=new Transport();new ProductIndexRepository(t).put(ProductIndexRepository.ALIAS,doc());assertTrue(t.path.contains("version_type=external&version=5&require_alias=true"));assertEquals("PUT",t.method);}
 @Test void tombstoneContainsNoOldProductDetails(){var t=new Transport();new ProductIndexRepository(t).put(ProductIndexRepository.ALIAS,EsProductDocument.tombstone(1,5));var n=JSON.valueToTree(t.body);assertEquals(3,n.size());assertFalse(n.path("search_visible").asBoolean());assertFalse(n.has("name"));}
 @Test void onlyVersionConflictCanBeTreatedAsSuperseded(){var t=new Transport();t.status=409;t.reply=JSON.valueToTree(Map.of("error",Map.of("type","version_conflict_engine_exception")));assertDoesNotThrow(()->new ProductIndexRepository(t).put(ProductIndexRepository.ALIAS,doc()));t.reply=JSON.valueToTree(Map.of("error",Map.of("type","other")));assertThrows(SearchFailure.class,()->new ProductIndexRepository(t).put(ProductIndexRepository.ALIAS,doc()));}
 @Test void mappingUsesSmartChineseNestedAndScaledPrice(){var n=JSON.valueToTree(new ProductIndexRepository(new Transport()).mapping());assertEquals("smartcn",n.at("/mappings/properties/name/analyzer").asText());assertEquals("nested",n.at("/mappings/properties/attributes/type").asText());assertEquals(100,n.at("/mappings/properties/minPrice/scaling_factor").asInt());}
 @Test void queryNeverPretendsPartialResultsAreComplete(){var t=new Transport();t.reply=JSON.valueToTree(Map.of("timed_out",true));assertThrows(SearchFailure.class,()->new ProductIndexRepository(t).query(Map.of()));t.status=503;assertThrows(SearchFailure.class,()->new ProductIndexRepository(t).query(Map.of()));}
 @Test void arbitraryIndexPathsAndOverflowAreRejected(){assertThrows(IllegalArgumentException.class,()->ProductIndexRepository.validTarget("../_all"));var d=new EsProductDocument(1,Long.MAX_VALUE,false,null,null,null,0,null,null,List.of());assertThrows(SearchFailure.class,()->new ProductIndexRepository(new Transport()).put(ProductIndexRepository.ALIAS,d));}
}

