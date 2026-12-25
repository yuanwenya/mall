package com.yuan.mallsearch;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;
import java.util.*;
@Repository
public class ProductProjectionDao {
 private final JdbcTemplate db;private final com.fasterxml.jackson.databind.ObjectMapper json;
 public ProductProjectionDao(JdbcTemplate db,com.fasterxml.jackson.databind.ObjectMapper json){this.db=db;this.json=json;}
 @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
 public EsProductDocument loadCurrent(long id){
  var rows=db.query("SELECT p.id,p.version,p.name,p.brand_id,b.name brand_name,p.category_id,c.name category_name,p.min_price,p.publish_status,p.delete_status,EXISTS(SELECT 1 FROM pms_sku_stock s WHERE s.product_id=p.id AND s.status=1) sellable FROM pms_product p JOIN pms_product_category c ON c.id=p.category_id LEFT JOIN pms_brand b ON b.id=p.brand_id WHERE p.id=?",
   (r,n)->new EsProductDocument(r.getLong("id"),r.getLong("version"),r.getInt("publish_status")==1&&r.getInt("delete_status")==0&&r.getBoolean("sellable"),r.getString("name"),r.getObject("brand_id")==null?null:r.getLong("brand_id"),r.getString("brand_name"),r.getLong("category_id"),r.getString("category_name"),r.getBigDecimal("min_price"),List.of()),id);
  if(rows.isEmpty())throw new SearchFailure("Product missing: physical deletion is unsupported");
  var p=rows.get(0);if(!p.search_visible())return EsProductDocument.tombstone(p.id(),p.version());
  var attributes=db.query("SELECT a.id,a.name,v.value FROM pms_product_attribute_value v JOIN pms_product_attribute a ON a.id=v.attribute_id WHERE v.product_id=? ORDER BY a.id",
   (r,n)->new EsProductDocument.Attribute(r.getLong(1),r.getString(2),r.getString(3)),id);
  var all=new LinkedHashSet<>(attributes);
  var definitions=db.query("SELECT id,name FROM pms_product_attribute WHERE category_id=? AND type=0 ORDER BY id",(r,n)->new EsProductDocument.Attribute(r.getLong(1),r.getString(2),""),p.categoryId());
  for(String raw:db.queryForList("SELECT spec_json FROM pms_sku_stock WHERE product_id=? AND status=1 ORDER BY id",String.class,id)){
   try{var spec=json.readTree(raw);for(var d:definitions){var value=spec.get(d.name());if(value!=null&&value.isTextual())all.add(new EsProductDocument.Attribute(d.id(),d.name(),value.asText()));}}
   catch(Exception e){throw new SearchFailure("Invalid persisted SKU specification",e);}
  }
  return new EsProductDocument(p.id(),p.version(),true,p.name(),p.brandId(),p.brandName(),p.categoryId(),p.categoryName(),p.minPrice(),List.copyOf(all));
 }
 public List<Long> page(long after,long upper,int size){return db.queryForList("SELECT id FROM pms_product WHERE id>? AND id<=? ORDER BY id LIMIT ?",Long.class,after,upper,size);}
 public long upper(){return Objects.requireNonNull(db.queryForObject("SELECT COALESCE(MAX(id),0) FROM pms_product",Long.class));}
}

