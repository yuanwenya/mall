package com.yuan.mallsearch;
import java.util.*;
public final class SearchDsl {
 private SearchDsl(){}
 public static Map<String,Object> build(ProductQuery q,boolean facets){
  var filters=new ArrayList<Object>();filters.add(Map.of("term",Map.of("search_visible",true)));
  if(q.brandId()!=null)filters.add(Map.of("term",Map.of("brandId",q.brandId())));
  if(q.categoryId()!=null)filters.add(Map.of("term",Map.of("categoryId",q.categoryId())));
  var range=new LinkedHashMap<String,Object>();if(q.minPrice()!=null)range.put("gte",q.minPrice());if(q.maxPrice()!=null)range.put("lte",q.maxPrice());
  if(!range.isEmpty())filters.add(Map.of("range",Map.of("minPrice",range)));
  for(String raw:q.attributes()){
   int at=raw.indexOf(':');long id=Long.parseLong(raw.substring(0,at));String value=raw.substring(at+1);
   filters.add(Map.of("nested",Map.of("path","attributes","query",Map.of("bool",Map.of("filter",List.of(Map.of("term",Map.of("attributes.id",id)),Map.of("term",Map.of("attributes.value",value))))))));
  }
  var bool=new LinkedHashMap<String,Object>();bool.put("filter",filters);
  if(!q.keyword().isBlank())bool.put("must",List.of(Map.of("match",Map.of("name",Map.of("query",q.keyword(),"operator","and")))));
  var body=new LinkedHashMap<String,Object>();body.put("query",Map.of("bool",bool));body.put("track_total_hits",true);
  body.put("from",facets?0:(q.pageNum()-1)*q.pageSize());body.put("size",facets?0:q.pageSize());
  String field=switch(q.sort()){case "priceAsc","priceDesc"->"minPrice";case "newest"->"id";default->"_score";};
  String direction=q.sort().equals("priceAsc")?"asc":"desc";
  body.put("sort",List.of(Map.of(field,direction),Map.of("id","asc")));
  if(facets)body.put("aggs",Map.of("brands",bucket("brandId","brandName"),"categories",bucket("categoryId","categoryName"),
   "attributes",Map.of("nested",Map.of("path","attributes"),"aggs",Map.of("ids",Map.of("terms",Map.of("field","attributes.id","size",100),"aggs",Map.of("names",Map.of("terms",Map.of("field","attributes.name","size",1)),"values",Map.of("terms",Map.of("field","attributes.value","size",100))))))));
  return body;
 }
 private static Map<String,Object> bucket(String id,String name){return Map.of("terms",Map.of("field",id,"size",100),"aggs",Map.of("names",Map.of("terms",Map.of("field",name,"size",1))));}
}

