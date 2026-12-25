package com.yuan.mallcartwriteapi.web;

import com.yuan.mallportal.member.service.MemberAddressChangeService;
import com.yuan.mallportal.member.session.MemberSessionReader;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import com.yuan.mallportal.member.web.MemberInternalAccessFilter;
import com.yuan.mallportal.member.web.MemberInternalResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/member/address")
public class PublicMemberAddressChangeController {
    private final MemberSessionReader members;
    private final MemberAddressChangeService addresses;

    public PublicMemberAddressChangeController(MemberSessionReader members, MemberAddressChangeService addresses) {
        this.members = members;
        this.addresses = addresses;
    }

    @PostMapping("/update/{id}")
    public MemberInternalResponse<Integer> update(@PathVariable("id") long id,
            @RequestBody MemberAddressAddCommand command, HttpServletRequest request) {
        return response("修改成功", addresses.update(members.current(), id, command), request);
    }

    @PostMapping("/delete/{id}")
    public MemberInternalResponse<Integer> delete(@PathVariable("id") long id, HttpServletRequest request) {
        return response("删除成功", addresses.delete(members.current(), id), request);
    }

    private MemberInternalResponse<Integer> response(String message, int count, HttpServletRequest request) {
        return new MemberInternalResponse<>(200, message, count,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
