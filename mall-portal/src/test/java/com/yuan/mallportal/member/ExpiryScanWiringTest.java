package com.yuan.mallportal.member;

import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallcartwriteapi.OrderLifecycleConfiguration;
import com.yuan.mallportal.lifecycle.*;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import java.sql.Connection;
import java.time.Clock;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.datasource.AbstractDataSource;
import static org.junit.jupiter.api.Assertions.*;

/** Actual lifecycle configuration, disabled scheduled job, no JDBC or Redis allowed. */
class ExpiryScanWiringTest {
 @Test void registersOneConfiguredScannerAndDisabledJobDoesNotTouchResources()throws Exception{
  var sql=new org.apache.ibatis.session.Configuration();
  sql.setEnvironment(new Environment("offline",new SpringManagedTransactionFactory(),new AbstractDataSource(){
   public Connection getConnection(){throw new AssertionError("No JDBC permitted");}
   public Connection getConnection(String u,String p){throw new AssertionError("No JDBC permitted");}
  }));
  try(var in=getClass().getClassLoader().getResourceAsStream("mapper/OrderLifecycleMapper.xml")){new XMLMapperBuilder(in,sql,"lifecycle",sql.getSqlFragments()).parse();}
  try(var context=new AnnotationConfigApplicationContext()){
   context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("offline",Map.of(
    "mall.order.expiry-scan-enabled","false","mall.order.expiry-scan-page-size","3",
    "mall.order.expiry-scan-max-pages","2","mall.order.expiry-scan-instance","offline-wiring")));
   context.registerBean(SqlSessionFactory.class,()->new SqlSessionFactoryBuilder().build(sql));
   context.registerBean(Clock.class,()->ExpiryScanTest.CLOCK);
   context.registerBean(MemberAccountService.class,()->new MemberAccountService(null));
   context.registerBean(MemberSessionReader.class,()->new MemberSessionReader(new StpLogic("member")));
   context.register(OrderLifecycleConfiguration.class);context.refresh();
   assertEquals(new ExpiryScanSettings(3,2,"offline-wiring"),context.getBean(ExpiryScanSettings.class));
   assertEquals(1,context.getBeansOfType(ExpiredOrderScanJob.class).size());
   context.getBean(ExpiredOrderScanJob.class).scanPage();
   assertNull(context.getBean(OrderExpiryService.class).lastReport());
  }
 }
}
