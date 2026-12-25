package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
public class ElasticTransport {
 public record Reply(int status,JsonNode body){}
 private final URI base;private final String apiKey;private final ObjectMapper json;private final HttpClient http;
 public ElasticTransport(String url,String key,ObjectMapper json){
  base=URI.create(url);if(!SetHolder.valid(base))throw new IllegalArgumentException("Invalid Elasticsearch URL");
  apiKey=key;this.json=json;http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
 }
 private static class SetHolder{static boolean valid(URI u){return ("http".equals(u.getScheme())||"https".equals(u.getScheme()))&&u.getHost()!=null&&u.getUserInfo()==null&&u.getQuery()==null&&u.getFragment()==null&&(u.getPath().isEmpty()||u.getPath().equals("/"));}}
 public Reply request(String method,String path,Object body){
  try{
   var b=HttpRequest.newBuilder(URI.create(base.toString().replaceAll("/$","")+path)).timeout(Duration.ofSeconds(5)).header("Content-Type","application/json");
   if(apiKey!=null&&!apiKey.isBlank())b.header("Authorization","ApiKey "+apiKey);
   b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body),StandardCharsets.UTF_8));
   var r=http.send(b.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
   return new Reply(r.statusCode(),r.body().isBlank()?json.createObjectNode():json.readTree(r.body()));
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw new SearchFailure("Elasticsearch interrupted",e);}
  catch(Exception e){throw new SearchFailure("Elasticsearch outcome unknown",e);}
 }
}

