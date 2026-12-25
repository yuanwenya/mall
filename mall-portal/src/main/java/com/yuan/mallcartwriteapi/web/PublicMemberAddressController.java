package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.model.MemberReceiveAddress;
import com.yuan.mallportal.member.service.MemberAddressService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/member/address")
public class PublicMemberAddressController {
    private final MemberSessionReader members;
    private final MemberAddressService addresses;

    public PublicMemberAddressController(MemberSessionReader members, MemberAddressService addresses) {
        this.members = members;
        this.addresses = addresses;
    }

    @GetMapping("/list")
    public MemberInternalResponse<List<MemberReceiveAddress>> list(HttpServletRequest request) {
        return new MemberInternalResponse<>(200, "操作成功", addresses.list(members.current()), trace(request));
    }

    @GetMapping("/{id}")
    public MemberInternalResponse<MemberReceiveAddress> getItem(@PathVariable("id") long id, HttpServletRequest request) {
        return new MemberInternalResponse<>(200, "操作成功", addresses.getItem(members.current(), id), trace(request));
    }

    private String trace(HttpServletRequest request) {
        return (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE);
    }
}
