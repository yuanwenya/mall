package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.service.MemberAddressAddService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/member/address")
public class PublicMemberAddressAddController {
    private final MemberSessionReader members;
    private final MemberAddressAddService addresses;

    public PublicMemberAddressAddController(MemberSessionReader members, MemberAddressAddService addresses) {
        this.members = members;
        this.addresses = addresses;
    }

    @PostMapping("/add")
    public MemberInternalResponse<Integer> add(@RequestBody MemberAddressAddCommand command, HttpServletRequest request) {
        int count = addresses.add(members.current(), command);
        return new MemberInternalResponse<>(200, "添加成功", count,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
