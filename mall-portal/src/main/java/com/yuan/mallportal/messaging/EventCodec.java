package com.yuan.mallportal.messaging;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

public class EventCodec {
 public static final String TIMEOUT="order-timeout-v1", LIFECYCLE="order-lifecycle-v1";
 public static final Set<String> TYPES=Set.of("ORDER_TIMEOUT","ORDER_PAID","ORDER_CANCELLED","REFUND_REQUIRED");
 private final ObjectMapper json;
 public EventCodec(ObjectMapper mapper){json=mapper.copy();json.enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);}
 public OrderEvent from(OutboxMessage row){
  try {
   var payload=json.readTree(row.payload());
   if(payload==null||!payload.path("orderId").isIntegralNumber()||!payload.path("orderId").canConvertToLong()||payload.path("orderId").longValue()!=row.aggregateId())throw new InvalidOrderEventException();
   var event=new OrderEvent(1,row.eventId(),row.aggregateId(),row.aggregateVersion(),row.eventType(),row.createdAt(),row.aggregateId(),row.eventType().equals("ORDER_TIMEOUT")?row.orderExpireAt():null);
   validate(event);return event;
  } catch(InvalidOrderEventException e){throw e;}catch(Exception e){throw new InvalidOrderEventException();}
 }
 public byte[] encode(OrderEvent e){
  validate(e);
  ObjectNode n=json.createObjectNode();
  n.put("schemaVersion",e.schemaVersion());n.put("eventId",e.eventId());n.put("aggregateId",e.aggregateId());
  n.put("aggregateVersion",e.aggregateVersion());n.put("eventType",e.eventType());n.put("occurredAt",e.occurredAt().toString());
  var p=n.putObject("payload");p.put("orderId",e.orderId());if(e.expireAtUtc()!=null)p.put("expireAtUtc",e.expireAtUtc().toString());
  try{return json.writeValueAsBytes(n);}catch(Exception failure){throw new InvalidOrderEventException();}
 }
 public OrderEvent decode(byte[] body){
  if(body==null||body.length==0||body.length>65536)throw new InvalidOrderEventException();
  try {
   JsonNode n=json.readerFor(JsonNode.class).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(body);
   if(!n.isObject()||n.size()!=7||!n.path("schemaVersion").isIntegralNumber()||!n.path("schemaVersion").canConvertToInt()||!n.path("aggregateId").isIntegralNumber()||!n.path("aggregateVersion").isIntegralNumber()
     ||!n.path("aggregateId").canConvertToLong()||!n.path("aggregateVersion").canConvertToLong()
     ||!n.path("eventId").isTextual()||!n.path("eventType").isTextual()||!n.path("occurredAt").isTextual())throw new InvalidOrderEventException();
   var p=n.path("payload");
   boolean timeout="ORDER_TIMEOUT".equals(n.path("eventType").asText());
   if(!p.isObject()||p.size()!=(timeout?2:1)||!p.path("orderId").isIntegralNumber()||!p.path("orderId").canConvertToLong()||(timeout&&!p.path("expireAtUtc").isTextual()))throw new InvalidOrderEventException();
   var e=new OrderEvent(n.path("schemaVersion").intValue(),n.path("eventId").asText(),n.path("aggregateId").longValue(),n.path("aggregateVersion").longValue(),n.path("eventType").asText(),LocalDateTime.parse(n.path("occurredAt").asText()),p.path("orderId").longValue(),timeout?LocalDateTime.parse(p.path("expireAtUtc").asText()):null);
   validate(e);return e;
  }catch(InvalidOrderEventException e){throw e;}catch(Exception e){throw new InvalidOrderEventException();}
 }
 private static void validate(OrderEvent e){
  if(e==null||e.schemaVersion()!=1||e.eventId()==null||!e.eventId().matches("[A-Za-z0-9_-]{8,64}")||e.aggregateId()<=0||e.orderId()!=e.aggregateId()||e.aggregateVersion()<0||!TYPES.contains(e.eventType())||e.occurredAt()==null||("ORDER_TIMEOUT".equals(e.eventType())&&e.expireAtUtc()==null))throw new InvalidOrderEventException();
 }
 public static String hash(byte[] body){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 public static String failureKey(String consumer,byte[] body){return hash((consumer+"\n"+Base64.getEncoder().encodeToString(body)).getBytes(StandardCharsets.UTF_8));}
}

