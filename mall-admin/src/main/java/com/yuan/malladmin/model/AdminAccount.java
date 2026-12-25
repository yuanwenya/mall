package com.yuan.malladmin.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

public class AdminAccount {
    private Long id;
    private String username;
    private String passwordHash;
    private Integer enabled;
    private Long authzVersion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    @JsonIgnore
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
    public Long getAuthzVersion() { return authzVersion; }
    public void setAuthzVersion(Long authzVersion) { this.authzVersion = authzVersion; }
}
