package com.yuan.mallportal.pricing;

/** Server-loaded template aggregate; not a request body or proof of trusted data origin. */
public record CouponDefinition(long id, CouponScope scope,
                               CouponAmountRule amountRule, CouponValidity validity) {
    public CouponDefinition {
        if (id <= 0 || scope == null || amountRule == null || validity == null) {
            throw new IllegalArgumentException("券模板及规则不能为空或无效");
        }
    }
}
