package com.yuan.mallportal.member.model;

/** Internal credential verification input; never return this object as an API response. */
public record MemberCredentials(long id, String username, String passwordHash,
                                 int status, long authVersion) {
    @Override
    public String toString() {
        return "MemberCredentials[id=" + id + ", passwordHash=<redacted>]";
    }
}
