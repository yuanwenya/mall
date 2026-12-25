package com.yuan.mallcartwriteapi;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Separate write process; the member query API and pricing CLI keep their existing configuration. */
public class CartWriteApiApplication {
    public static void main(String[] args) {
        new SpringApplicationBuilder(CartWriteApiConfiguration.class)
                .profiles("cart-write-api").web(WebApplicationType.SERVLET).run(args);
    }
}
