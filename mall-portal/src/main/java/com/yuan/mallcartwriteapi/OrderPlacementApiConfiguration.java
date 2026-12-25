package com.yuan.mallcartwriteapi;
import com.yuan.mallcartwriteapi.web.*;
import com.yuan.mallportal.member.mapper.*;
import com.yuan.mallportal.member.service.*;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods = false)
@Import({OrderPlacementTxService.class,OrderPlacementFacade.class,OrderStockReservationService.class,
        OrderBenefitHoldService.class,PublicOrderPlacementController.class,OrderPlacementExceptionHandler.class})
public class OrderPlacementApiConfiguration {
    @Bean public OrderSnapshotAssembler orderSnapshotAssembler() { return new OrderSnapshotAssembler(); }
    @Bean public MapperFactoryBean<OrderPlacementMapper> orderPlacementMapper(SqlSessionFactory f) { return mapper(OrderPlacementMapper.class,f); }
    @Bean public MapperFactoryBean<OrderWriteMapper> orderWriteMapper(SqlSessionFactory f) { return mapper(OrderWriteMapper.class,f); }
    @Bean public MapperFactoryBean<OrderSnapshotMapper> orderSnapshotMapper(SqlSessionFactory f) { return mapper(OrderSnapshotMapper.class,f); }
    @Bean public MapperFactoryBean<OrderStockMapper> orderStockMapper(SqlSessionFactory f) { return mapper(OrderStockMapper.class,f); }
    @Bean public MapperFactoryBean<OrderBenefitMapper> orderBenefitMapper(SqlSessionFactory f) { return mapper(OrderBenefitMapper.class,f); }
    private <T> MapperFactoryBean<T> mapper(Class<T> type,SqlSessionFactory f) {
        var bean=new MapperFactoryBean<>(type); bean.setSqlSessionFactory(f); return bean;
    }
}
