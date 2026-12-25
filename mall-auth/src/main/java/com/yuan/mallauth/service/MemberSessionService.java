package com.yuan.mallauth.service;

import com.yuan.mallauth.dto.MemberLoginCommand;
import com.yuan.mallauth.dto.MemberLoginTokenView;
import com.yuan.mallauth.dto.MemberPrincipal;
import org.springframework.stereotype.Service;

@Service
public class MemberSessionService {
    private final MemberAccountVerifier verifier;
    private final MemberSessionGateway sessions;
    private final MemberAccountStateVerifier states;

    public MemberSessionService(MemberAccountVerifier verifier, MemberSessionGateway sessions,
                                  MemberAccountStateVerifier states) {
        this.verifier = verifier;
        this.sessions = sessions;
        this.states = states;
    }

    public MemberLoginTokenView login(MemberLoginCommand command) {
        var principal = verifier.verify(command);
        return sessions.login(principal);
    }

    public void logout() { sessions.logout(); }
    public MemberPrincipal currentSnapshot() { return sessions.currentSnapshot(); }
    public MemberPrincipal current() { return states.verify(sessions.currentSnapshot()); }
}
