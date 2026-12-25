package com.yuan.mallmemberapi;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Separate entry point: the original mall-portal pricing CLI remains unchanged. */
public class MemberApiApplication {
    public static void main(String[] args) {
        new SpringApplicationBuilder(MemberApiConfiguration.class)
                .profiles("member-api").web(WebApplicationType.SERVLET).run(args);
    }
}
