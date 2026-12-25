package com.yuan.mallportal.member.web;

import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.MemberCredentialService;
import com.yuan.mallportal.member.service.MemberAccountService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.*;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/internal/member/accounts")
public class MemberInternalAccountController {
    private final MemberCredentialService credentials;
    private final MemberAccountService accounts;
    public MemberInternalAccountController(MemberCredentialService credentials, MemberAccountService accounts) {
        this.credentials = credentials;
        this.accounts = accounts;
    }

    @PostMapping("/current")
    public MemberInternalResponse<MemberIdentity> current(@RequestBody MemberIdentity snapshot,
                                                         HttpServletRequest request) {
        var account = accounts.requireActiveAccount(snapshot);
        var identity = new MemberIdentity(account.id(), account.username(), "member", account.authVersion());
        return new MemberInternalResponse<>(200, "操作成功", identity,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }

    @PostMapping("/verify")
    public MemberInternalResponse<MemberIdentity> verify(@RequestBody MemberCredentialCommand command,
                                                        HttpServletRequest request) {
        MemberIdentity identity = credentials.verify(command.getUsername(), command.getPassword());
        return new MemberInternalResponse<>(200, "核验成功", identity,
                (String) request.getAttribute(MemberInternalAccessFilter.TRACE_ATTRIBUTE));
    }
}
