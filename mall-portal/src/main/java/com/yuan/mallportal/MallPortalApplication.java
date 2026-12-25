package com.yuan.mallportal;

import com.yuan.mallportal.pricing.CheckoutSelectionParser;
import com.yuan.mallportal.pricing.CheckoutService;
import java.util.List;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
public class MallPortalApplication {
    public static void main(String[] args) {
        List<String> values = new DefaultApplicationArguments(args).getOptionValues("checkout.items");
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException("请提供一个--checkout.items=101:1,102:2参数");
        }
        var selections = new CheckoutSelectionParser().parse(values.get(0));
        try (var context = new SpringApplicationBuilder(MallPortalApplication.class)
                .web(WebApplicationType.NONE).run(args)) {
            var service = context.getBean(CheckoutService.class);
            if (context.getEnvironment().getProperty("checkout.promotions", Boolean.class, false)) {
                var preview = service.previewPromotions(selections);
                for (var line : preview.lines()) {
                    System.out.printf("skuId=%d quantity=%d unitPrice=%s original=%s discount=%s payable=%s%n",
                            line.skuId(), line.quantity(), line.originalUnitPrice().toPlainString(),
                            line.originalAmount().toPlainString(), line.promotionAmount().toPlainString(),
                            line.payableAmount().toPlainString());
                    for (var step : line.steps()) {
                        System.out.printf("  type=%s qualified=%s before=%s discount=%s after=%s%n",
                                step.type(), step.qualified(), step.beforeAmount().toPlainString(),
                                step.discountAmount().toPlainString(), step.afterAmount().toPlainString());
                    }
                }
                System.out.printf("originalAmount=%s promotionAmount=%s payableAmount=%s%n",
                        preview.originalAmount().toPlainString(), preview.promotionAmount().toPlainString(),
                        preview.payableAmount().toPlainString());
                return;
            }
            var result = service.previewGoods(selections);
            for (var line : result.lines()) {
                System.out.printf("skuId=%d quantity=%d unitPrice=%s lineAmount=%s%n",
                        line.skuId(), line.quantity(), line.unitPrice().toPlainString(),
                        line.lineAmount().toPlainString());
            }
            System.out.println("goodsAmount=" + result.goodsAmount().toPlainString());
        }
    }
}
