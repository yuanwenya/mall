package com.yuan.malladmin.dto;

public class AdminIdentity {
    private final Long id;
    private final String username;
    private final String loginType;
    private final Long authzVersion;

    public AdminIdentity(Long id, String username, Long authzVersion) {
        this.id = id;
        this.username = username;
        this.loginType = "admin";
        this.authzVersion = authzVersion;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getLoginType() { return loginType; }
    public Long getAuthzVersion() { return authzVersion; }
}
