package com.yuan.mallportal.config;

import com.yuan.mallportal.mapper.CheckoutSkuMapper;
import com.yuan.mallportal.mapper.CheckoutPromotionMapper;
import com.yuan.mallportal.pricing.PromotionPricingService;
import com.yuan.mallportal.pricing.CheckoutItemNormalizer;
import com.yuan.mallportal.pricing.CheckoutService;
import com.yuan.mallportal.pricing.PricingService;
import com.yuan.mallportal.pricing.CheckoutQuoteFacade;
import com.yuan.mallportal.pricing.CouponPricingService;
import com.yuan.mallportal.pricing.CouponScopeService;
import com.yuan.mallportal.pricing.DiscountAllocator;
import com.yuan.mallportal.pricing.IntegrationPricingService;
import com.yuan.mallportal.pricing.FreightPricingService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class CheckoutPricingConfig {
    @Bean
    public Clock checkoutClock() {
        return Clock.systemUTC();
    }

    @Bean
    public DiscountAllocator discountAllocator() {
        return new DiscountAllocator();
    }

    @Bean
    public CouponScopeService couponScopeService() {
        return new CouponScopeService();
    }

    @Bean
    public CouponPricingService couponPricingService(CouponScopeService scopeService,
                                                     DiscountAllocator allocator, Clock clock) {
        return new CouponPricingService(scopeService, allocator, clock);
    }

    @Bean
    public IntegrationPricingService integrationPricingService(DiscountAllocator allocator) {
        return new IntegrationPricingService(allocator);
    }

    @Bean
    public FreightPricingService freightPricingService() {
        return new FreightPricingService();
    }

    @Bean
    public CheckoutQuoteFacade checkoutQuoteFacade(CheckoutService checkoutService,
                                                      CouponPricingService couponService,
                                                      IntegrationPricingService integrationService,
                                                      FreightPricingService freightService) {
        return new CheckoutQuoteFacade(checkoutService, couponService, integrationService, freightService);
    }

    @Bean
    public CheckoutItemNormalizer checkoutItemNormalizer() {
        return new CheckoutItemNormalizer();
    }

    @Bean
    public PricingService pricingService() {
        return new PricingService();
    }

    @Bean
    public PromotionPricingService promotionPricingService(PricingService pricingService) {
        return new PromotionPricingService(pricingService);
    }

    @Bean
    public CheckoutService checkoutService(CheckoutItemNormalizer normalizer,
                                           CheckoutSkuMapper skuMapper,
                                           PricingService pricingService,
                                           CheckoutPromotionMapper promotionMapper,
                                           PromotionPricingService promotionPricingService) {
        return new CheckoutService(normalizer, skuMapper, pricingService,
                promotionMapper, promotionPricingService);
    }
}
