package com.xinyuan.cms.vo;

import java.time.LocalDateTime;

/**
 * 公司成员视图。
 */
public class CompanyMemberVO {

    private Long userId;
    private String username;
    private String nickname;
    private String phone;
    private String role;
    private LocalDateTime joinedAt;
    /** 是否为注册默认公司的固定管理员 */
    private Boolean fixedAdmin;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }

    public Boolean getFixedAdmin() {
        return fixedAdmin;
    }

    public void setFixedAdmin(Boolean fixedAdmin) {
        this.fixedAdmin = fixedAdmin;
    }

    public String getDisplayName() {
        return nickname == null || nickname.isBlank() ? username : nickname;
    }
}
