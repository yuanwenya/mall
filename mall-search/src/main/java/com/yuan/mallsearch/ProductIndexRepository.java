package com.yuan.mallsearch;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
public class ProductIndexRepository {
 public static final String ALIAS="mall-products";
 private final ElasticTransport es;
 public ProductIndexRepository(ElasticTransport es){this.es=es;}
 public JsonNode query(Map<String,Object> dsl){var r=es.request("POST","/"+ALIAS+"/_search",dsl);require(r);if(r.body().path("timed_out").asBoolean()||r.body().path("_shards").path("failed").asInt()>0)throw new SearchFailure("Partial search result");return r.body();}
 public void put(String index,EsProductDocument p){
  validTarget(index);if(p.version()<0||p.version()==Long.MAX_VALUE)throw new SearchFailure("Product version out of range");
  Object source=p.search_visible()?p:Map.of("id",p.id(),"version",p.version(),"search_visible",false);
  var r=es.request("PUT","/"+index+"/_doc/"+p.id()+"?version_type=external&version="+(p.version()+1)+(ALIAS.equals(index)?"&require_alias=true":""),source);
  if(r.status()==409&&"version_conflict_engine_exception".equals(r.body().path("error").path("type").asText()))return;
  require(r);
 }
 public static void validTarget(String value){if(!ALIAS.equals(value)&&!value.matches("mall-products-v[0-9]{8,20}"))throw new IllegalArgumentException("Invalid index target");}
 public Map<String,Object> mapping(){
  var props=new LinkedHashMap<String,Object>();
  for(String n:List.of("id","version","brandId","categoryId"))props.put(n,Map.of("type","long"));
  props.put("search_visible",Map.of("type","boolean"));props.put("name",Map.of("type","text","analyzer","smartcn"));
  for(String n:List.of("brandName","categoryName"))props.put(n,Map.of("type","keyword"));
  props.put("minPrice",Map.of("type","scaled_float","scaling_factor",100));
  props.put("attributes",Map.of("type","nested","properties",Map.of("id",Map.of("type","long"),"name",Map.of("type","keyword"),"value",Map.of("type","keyword"))));
  return Map.of("settings",Map.of("number_of_shards",1,"number_of_replicas",0),"mappings",Map.of("dynamic","strict","properties",props));
 }
 public void create(String target){validTarget(target);if(ALIAS.equals(target))throw new IllegalArgumentException("Physical index required");require(es.request("PUT","/"+target,mapping()));}
 public Set<String> targets(){var r=es.request("GET","/_alias/"+ALIAS,null);if(r.status()==404)return Set.of();require(r);var set=new TreeSet<String>();r.body().fieldNames().forEachRemaining(set::add);return set;}
 public void refresh(String index){require(es.request("POST","/"+index+"/_refresh",null));}
 public long count(String index){var r=es.request("GET","/"+index+"/_count",null);require(r);return r.body().path("count").asLong(-1);}
 public void verifySample(String index,EsProductDocument p){var r=es.request("GET","/"+index+"/_doc/"+p.id(),null);require(r);var s=r.body().path("_source");if(s.path("id").asLong()!=p.id()||s.path("version").asLong(-1)!=p.version()||s.path("search_visible").asBoolean()!=p.search_visible()||(p.search_visible()&&!p.name().equals(s.path("name").asText())))throw new SearchFailure("Rebuild sample mismatch");}
 public void switchAlias(Set<String> expected,String target){
  if(!targets().equals(expected))throw new SearchFailure("Alias changed during rebuild");
  var actions=new ArrayList<Object>();for(String old:expected)actions.add(Map.of("remove",Map.of("index",old,"alias",ALIAS,"must_exist",true)));
  actions.add(Map.of("add",Map.of("index",target,"alias",ALIAS,"is_write_index",true)));
  require(es.request("POST","/_aliases",Map.of("actions",actions)));
  if(!targets().equals(Set.of(target)))throw new SearchFailure("Alias switch result unknown; inspect before recovery");
 }
 static void require(ElasticTransport.Reply r){if(r.status()<200||r.status()>=300)throw new SearchFailure("Elasticsearch HTTP "+r.status());}
}

