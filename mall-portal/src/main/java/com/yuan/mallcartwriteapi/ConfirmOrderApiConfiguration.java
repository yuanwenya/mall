package com.yuan.mallcartwriteapi;
import com.yuan.mallportal.config.CheckoutPricingConfig;
import com.yuan.mallportal.mapper.CheckoutPromotionMapper;
import com.yuan.mallportal.mapper.CheckoutSkuMapper;
import com.yuan.mallportal.member.mapper.MemberCartMapper;
import com.yuan.mallportal.member.mapper.MemberCouponMapper;
import com.yuan.mallportal.member.mapper.MemberCouponQueryMapper;
import com.yuan.mallportal.member.service.*;
import com.yuan.mallcartwriteapi.web.PublicConfirmOrderController;
import com.yuan.mallportal.member.web.MemberCheckoutExceptionHandler;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.context.annotation.*;
@Configuration(proxyBeanMethods = false)
@Import({CheckoutPricingConfig.class, CartSelectionService.class, MemberCouponReadService.class,
        MemberCheckoutService.class, ConfirmOrderService.class, PublicConfirmOrderController.class,
        MemberCheckoutExceptionHandler.class, CouponCandidateService.class, MemberCouponQueryService.class})
public class ConfirmOrderApiConfiguration {
    @Bean
    public MapperFactoryBean<MemberCouponQueryMapper> confirmCouponQueryMapper(SqlSessionFactory factory) {
        return mapper(MemberCouponQueryMapper.class, factory);
    }
    @Bean
    public MapperFactoryBean<MemberCartMapper> confirmCartMapper(SqlSessionFactory factory) {
        return mapper(MemberCartMapper.class, factory);
    }
    @Bean
    public MapperFactoryBean<MemberCouponMapper> confirmCouponMapper(SqlSessionFactory factory) {
        return mapper(MemberCouponMapper.class, factory);
    }
    @Bean
    public MapperFactoryBean<CheckoutSkuMapper> confirmSkuMapper(SqlSessionFactory factory) {
        return mapper(CheckoutSkuMapper.class, factory);
    }
    @Bean
    public MapperFactoryBean<CheckoutPromotionMapper> confirmPromotionMapper(SqlSessionFactory factory) {
        return mapper(CheckoutPromotionMapper.class, factory);
    }
    private <T> MapperFactoryBean<T> mapper(Class<T> type, SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(type);
        bean.setSqlSessionFactory(factory);
        return bean;
    }
}
