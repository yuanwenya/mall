package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.ObjectMapper;import java.nio.charset.StandardCharsets;import java.security.*;import java.util.*;
public record ProductChange(String eventId,long productId,long version) {
 public ProductChange {if(eventId==null||!eventId.matches("[A-Za-z0-9_-]{8,64}")||productId<=0||version<0||version==Long.MAX_VALUE)throw new IllegalArgumentException("Invalid product event");}
 public static ProductChange decode(byte[] bytes,ObjectMapper json){
  if(bytes.length>65536)throw new IllegalArgumentException("Event too large");
  try{var decoder=json.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);var n=decoder.readerFor(com.fasterxml.jackson.databind.JsonNode.class).with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(bytes);com.fasterxml.jackson.databind.JsonNode node=(com.fasterxml.jackson.databind.JsonNode)n;
   if(node.size()!=4||!node.path("schemaVersion").isInt()||node.path("schemaVersion").asInt()!=1||!node.path("productId").isIntegralNumber()||!node.path("productId").canConvertToLong()||!node.path("version").isIntegralNumber()||!node.path("version").canConvertToLong())throw new IllegalArgumentException("Invalid event");
   return new ProductChange(node.path("eventId").textValue(),node.path("productId").longValue(),node.path("version").longValue());
  }catch(Exception e){throw new IllegalArgumentException("Invalid product event");}
 }
 public Map<String,Object> wire(){return Map.of("schemaVersion",1,"eventId",eventId,"productId",productId,"version",version);}
 public String hash(){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((eventId+"\n"+productId+"\n"+version).getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}

