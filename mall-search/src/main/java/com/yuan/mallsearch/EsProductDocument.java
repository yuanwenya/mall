package com.yuan.mallsearch;
import java.math.BigDecimal;
import java.util.List;
public record EsProductDocument(long id,long version,boolean search_visible,String name,
 Long brandId,String brandName,long categoryId,String categoryName,BigDecimal minPrice,List<Attribute> attributes) {
 public record Attribute(long id,String name,String value){}
 public EsProductDocument {attributes=List.copyOf(attributes);}
 public static EsProductDocument tombstone(long id,long version){return new EsProductDocument(id,version,false,null,null,null,0,null,null,List.of());}
}

