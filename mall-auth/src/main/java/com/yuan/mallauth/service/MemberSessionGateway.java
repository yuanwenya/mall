package com.yuan.mallauth.service;

import com.yuan.mallauth.dto.MemberLoginTokenView;
import com.yuan.mallauth.dto.MemberPrincipal;

public interface MemberSessionGateway {
    MemberLoginTokenView login(MemberPrincipal principal);
    MemberPrincipal currentSnapshot();
    void logout();
}
