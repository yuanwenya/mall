package com.yuan.mallportal.pricing;

import com.yuan.mallportal.config.CheckoutPricingConfig;
import com.yuan.mallportal.mapper.CheckoutSkuMapper;
import com.yuan.mallportal.mapper.CheckoutPromotionMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutPricingConfigTest {
    @Test
    void wiresPricingBeansWithoutStartingTheDatabaseApplication() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(CheckoutSkuMapper.class,
                    () -> ids -> List.of(new SkuQuote(101, new BigDecimal("19.90"), 10)));
            context.registerBean(CheckoutPromotionMapper.class, () -> ids -> List.of());
            context.register(CheckoutPricingConfig.class);
            context.refresh();
            assertNotNull(context.getBean(CheckoutQuoteFacade.class));
            assertNotNull(context.getBean(java.time.Clock.class));
            var result = context.getBean(CheckoutService.class)
                    .previewGoods(List.of(new SkuSelection(101, 2)));
            assertEquals(new BigDecimal("39.80"), result.goodsAmount());
        }
    }
}
