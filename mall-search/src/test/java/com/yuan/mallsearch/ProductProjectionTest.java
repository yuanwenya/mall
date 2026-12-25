package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import org.springframework.jdbc.core.*;import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ProductProjectionTest {
 static class Db extends JdbcTemplate {
  EsProductDocument head=IndexRepositoryTest.doc();boolean missing;String spec="{\"颜色\":\"黑色\"}";int queries;
  @Override @SuppressWarnings("unchecked") public <T>List<T> query(String sql,RowMapper<T> mapper,Object...args){
   queries++;
   if(sql.contains("brand_name"))return missing?List.of():List.of((T)head);
   if(sql.contains("v.value"))return List.of((T)new EsProductDocument.Attribute(45,"系统","Android"));
   return List.of((T)new EsProductDocument.Attribute(1,"颜色",""));
  }
  @Override @SuppressWarnings("unchecked") public <T>List<T> queryForList(String sql,Class<T> type,Object...args){queries++;return (List<T>)List.of(spec,spec);}
 }
 @Test void parametersAndSkuValuesAreCombinedWithoutDuplicates(){var d=new Db();var p=new ProductProjectionDao(d,IndexRepositoryTest.JSON).loadCurrent(1);assertEquals(2,p.attributes().size());assertTrue(p.attributes().contains(new EsProductDocument.Attribute(1,"颜色","黑色")));assertTrue(p.attributes().contains(new EsProductDocument.Attribute(45,"系统","Android")));}
 @Test void unpublishedProductBecomesMinimalTombstoneWithoutReadingOtherTables(){var d=new Db();var p=d.head;d.head=new EsProductDocument(p.id(),p.version(),false,p.name(),p.brandId(),p.brandName(),p.categoryId(),p.categoryName(),p.minPrice(),List.of());var tombstone=new ProductProjectionDao(d,IndexRepositoryTest.JSON).loadCurrent(1);assertFalse(tombstone.search_visible());assertNull(tombstone.name());assertTrue(tombstone.attributes().isEmpty());assertEquals(1,d.queries);}
 @Test void missingProductCannotInventUnversionedDeletion(){var d=new Db();d.missing=true;assertThrows(SearchFailure.class,()->new ProductProjectionDao(d,IndexRepositoryTest.JSON).loadCurrent(1));}
 @Test void invalidStoredSkuIsRetriableFailureNotSilentAttributeLoss(){var d=new Db();d.spec="{";assertThrows(SearchFailure.class,()->new ProductProjectionDao(d,IndexRepositoryTest.JSON).loadCurrent(1));}
}

