package com.yuan.mallcartwriteapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.mallcartwriteapi.filter.CartTraceIdFilter;
import com.yuan.mallcartwriteapi.web.CartAddController;
import com.yuan.mallcartwriteapi.web.CartAddExceptionHandler;
import com.yuan.mallcartwriteapi.web.CartQuantityController;
import com.yuan.mallcartwriteapi.web.CartQuantityExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicCartAddController;
import com.yuan.mallcartwriteapi.web.PublicCartAddExceptionHandler;
import com.yuan.mallcartwriteapi.web.PublicCartListController;
import com.yuan.mallcartwriteapi.web.PublicCartRemoveController;
import com.yuan.mallcartwriteapi.web.PublicCartProductController;
import com.yuan.mallcartwriteapi.web.PublicCartSkuChangeController;
import com.yuan.mallcartwriteapi.web.PublicCartCheckedController;
import com.yuan.mallcartwriteapi.web.PublicCartQuantityController;
import com.yuan.mallcartwriteapi.web.PublicMemberAddressController;
import com.yuan.mallcartwriteapi.web.PublicMemberAddressAddController;
import com.yuan.mallcartwriteapi.web.PublicMemberAddressChangeController;
import com.yuan.mallportal.member.mapper.MemberAddressChangeMapper;
import com.yuan.mallportal.member.service.MemberAddressChangeService;
import com.yuan.mallportal.member.mapper.MemberAddressWriteMapper;
import com.yuan.mallportal.member.service.MemberAddressAddService;
import com.yuan.mallcartwriteapi.web.MemberAddressExceptionHandler;
import com.yuan.mallportal.member.mapper.MemberAddressMapper;
import com.yuan.mallportal.member.service.MemberAddressService;
import com.yuan.mallportal.member.mapper.CartCheckedMapper;
import com.yuan.mallportal.member.service.CartCheckedService;
import com.yuan.mallportal.member.mapper.CartSkuChangeMapper;
import com.yuan.mallportal.member.service.CartSkuChangeService;
import com.yuan.mallportal.member.mapper.CartProductMapper;
import com.yuan.mallportal.member.service.CartProductService;
import com.yuan.mallportal.member.mapper.MemberAccountMapper;
import com.yuan.mallportal.member.mapper.MemberCartAddMapper;
import com.yuan.mallportal.member.mapper.MemberCartListMapper;
import com.yuan.mallportal.member.mapper.MemberCartRemoveMapper;
import com.yuan.mallportal.member.mapper.MemberCartWriteMapper;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.yuan.mallportal.member.service.CartAddService;
import com.yuan.mallportal.member.service.CartListService;
import com.yuan.mallportal.member.service.CartRemoveService;
import com.yuan.mallportal.member.service.CartQuantityService;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EnableTransactionManagement
@Import({MemberAccountService.class, CartQuantityService.class, CartQuantityController.class, CartQuantityExceptionHandler.class,
        CartAddService.class, CartAddController.class, CartAddExceptionHandler.class,
        MemberSessionConfiguration.class, PublicCartAddController.class, PublicCartAddExceptionHandler.class,
        CartListService.class, PublicCartListController.class,
        CartRemoveService.class, PublicCartRemoveController.class,
        CartProductService.class, PublicCartProductController.class,
        CartSkuChangeService.class, PublicCartSkuChangeController.class,
        CartCheckedService.class, PublicCartCheckedController.class,
        PublicCartQuantityController.class,
        MemberAddressService.class, PublicMemberAddressController.class, MemberAddressExceptionHandler.class,
        MemberAddressAddService.class, PublicMemberAddressAddController.class,
        MemberAddressChangeService.class, PublicMemberAddressChangeController.class,
        ConfirmOrderApiConfiguration.class, OrderPlacementApiConfiguration.class, OrderLifecycleConfiguration.class,
        OrderMessagingConfiguration.class, com.yuan.mallportal.deployment.DeploymentMetricsConfiguration.class})
public class CartWriteApiConfiguration {
    @Bean
    public MapperFactoryBean<MemberAddressChangeMapper> memberAddressChangeMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberAddressChangeMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberAddressWriteMapper> memberAddressWriteMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberAddressWriteMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberAddressMapper> memberAddressMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberAddressMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<CartCheckedMapper> cartCheckedMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(CartCheckedMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<CartSkuChangeMapper> cartSkuChangeMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(CartSkuChangeMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<CartProductMapper> cartProductMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(CartProductMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberCartRemoveMapper> cartRemoveMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberCartRemoveMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberCartListMapper> cartListMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberCartListMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberCartAddMapper> cartAddMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberCartAddMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberAccountMapper> cartWriteAccountMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberAccountMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public MapperFactoryBean<MemberCartWriteMapper> cartQuantityWriteMapper(SqlSessionFactory factory) {
        var bean = new MapperFactoryBean<>(MemberCartWriteMapper.class);
        bean.setSqlSessionFactory(factory);
        return bean;
    }

    @Bean
    public FilterRegistrationBean<MemberInternalAccessFilter> cartInternalAccessFilter(
            @Value("${mall.internal.credential:}") String credential, ObjectMapper mapper) {
        var registration = new FilterRegistrationBean<>(new MemberInternalAccessFilter(credential, mapper));
        registration.addUrlPatterns("/internal/*");
        registration.setOrder(-100);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<CartTraceIdFilter> cartPublicTraceFilter() {
        var registration = new FilterRegistrationBean<>(new CartTraceIdFilter());
        registration.addUrlPatterns("/cart/*", "/member/address/*", "/order/*", "/payment/*");
        registration.setOrder(-200);
        return registration;
    }
}
