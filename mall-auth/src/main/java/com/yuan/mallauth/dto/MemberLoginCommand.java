package com.yuan.mallauth.dto;

/** Credentials input: deliberately no field-printing toString implementation. */
public class MemberLoginCommand {
    private String username;
    private String password;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
