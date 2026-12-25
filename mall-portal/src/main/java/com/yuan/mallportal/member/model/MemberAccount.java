package com.yuan.mallportal.member.model;

/** Internal account snapshot, deliberately excluding password hashes. */
public record MemberAccount(long id, String username, int status,
                             long integrationPoints, long authVersion) {
}
