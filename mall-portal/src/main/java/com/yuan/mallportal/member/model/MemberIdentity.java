package com.yuan.mallportal.member.model;

/** Verified identity only; contains neither password hash nor token. */
public record MemberIdentity(long id, String username, String loginType, long authVersion) {
}
