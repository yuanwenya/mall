package com.yuan.malladmin;
import com.yuan.malladmin.deployment.TraceScope;
import org.slf4j.MDC;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TraceScopeTest {
 @Test void restoresOuterContextEvenWhenActionFails(){
  MDC.put("traceId","outer");
  try{
   assertThrows(IllegalStateException.class,()->{try(var scope=TraceScope.open("a".repeat(32))){assertEquals("a".repeat(32),TraceScope.current());throw new IllegalStateException();}});
   assertEquals("outer",MDC.get("traceId"));
  }finally{MDC.clear();}
 }
 @Test void invalidTraceCannotBeAcceptedAsContext(){
  try(var scope=TraceScope.open("untrusted\nvalue")){assertNull(TraceScope.current());}
 }
 @Test void outboxSqlCapturesCurrentTraceAsBoundMetadata()throws Exception{
  var configuration=new org.apache.ibatis.session.Configuration();
  try(var stream=getClass().getClassLoader().getResourceAsStream("mapper/OutboxMapper.xml")){
   new org.apache.ibatis.builder.xml.XMLMapperBuilder(stream,configuration,"mapper/OutboxMapper.xml",configuration.getSqlFragments()).parse();
  }
  try(var scope=TraceScope.open("b".repeat(32))){
   var sql=configuration.getMappedStatement("com.yuan.malladmin.mapper.OutboxMapper.insert").getBoundSql(java.util.Map.of());
   assertEquals("b".repeat(32),sql.getAdditionalParameter("requestTrace"));
   assertTrue(sql.getSql().contains("trace_id"));
  }
 }
}
