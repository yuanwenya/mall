package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;import java.util.*;
public class ProductSearchService {
 public record Page(long total,int pageNum,int pageSize,List<EsProductDocument> list){}
 public record Facet(long id,String name,List<String> values){}
 public record Facets(List<Facet> brands,List<Facet> categories,List<Facet> attributes){}
 private final ProductIndexRepository repository;private final ObjectMapper json;
 public ProductSearchService(ProductIndexRepository r,ObjectMapper json){repository=r;this.json=json;}
 public Page search(ProductQuery query){
  var hits=repository.query(SearchDsl.build(query,false)).path("hits");
  if(!"eq".equals(hits.path("total").path("relation").asText()))throw new SearchFailure("Search total is not exact");
  var list=new ArrayList<EsProductDocument>();
  try{for(var hit:hits.path("hits")){var p=json.treeToValue(hit.path("_source"),EsProductDocument.class);if(!p.search_visible())throw new SearchFailure("Unexpected hidden hit");list.add(p);}}
  catch(Exception e){throw new SearchFailure("Invalid search response",e);}
  return new Page(hits.path("total").path("value").asLong(),query.pageNum(),query.pageSize(),List.copyOf(list));
 }
 public Facets aggregate(ProductQuery query){var a=repository.query(SearchDsl.build(query,true)).path("aggregations");return new Facets(facets(a.path("brands")),facets(a.path("categories")),facets(a.path("attributes").path("ids")));}
 private List<Facet> facets(JsonNode group){var result=new ArrayList<Facet>();for(var b:group.path("buckets")){var names=b.path("names").path("buckets");var values=new ArrayList<String>();for(var v:b.path("values").path("buckets"))values.add(v.path("key").asText());result.add(new Facet(b.path("key").asLong(),names.isEmpty()?"":names.get(0).path("key").asText(),List.copyOf(values)));}return List.copyOf(result);}
}

