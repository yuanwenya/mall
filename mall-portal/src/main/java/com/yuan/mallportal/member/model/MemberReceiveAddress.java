package com.yuan.mallportal.member.model;

/** Current member address, not an immutable order shipping snapshot. */
public record MemberReceiveAddress(long id, long memberId, String name, String phoneNumber,
                                   int defaultStatus, String postCode, String province, String city,
                                   String region, String detailAddress) { }
