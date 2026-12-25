package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberCouponPage;
import com.yuan.mallportal.member.service.MemberCouponQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.*;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/internal/member/coupons")
public class MemberInternalCouponController {
    private final MemberCouponQueryService coupons;
    public MemberInternalCouponController(MemberCouponQueryService coupons) { this.coupons = coupons; }

    @PostMapping("/list")
    public MemberInternalResponse<MemberCouponPage> list(@RequestBody MemberCouponListCommand command,
                                                       HttpServletRequest request) {
        var page = coupons.list(command.identity(), command.pageNum(), command.pageSize());
        return new MemberInternalResponse<>(200, "查询成功", page,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
