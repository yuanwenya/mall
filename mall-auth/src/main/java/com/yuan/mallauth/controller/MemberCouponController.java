package com.yuan.mallauth.controller;

import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.MemberCouponListQuery;
import com.yuan.mallauth.dto.MemberCouponPageView;
import com.yuan.mallauth.service.MemberCouponQueryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/member/coupons")
public class MemberCouponController {
    private final MemberCouponQueryService coupons;
    public MemberCouponController(MemberCouponQueryService coupons) { this.coupons = coupons; }

    @PostMapping("/list")
    public ApiResponse<MemberCouponPageView> list(@Valid @RequestBody MemberCouponListQuery query) {
        return new ApiResponse<>(200, "查询成功", coupons.list(query));
    }
}
