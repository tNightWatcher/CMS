package com.xinyuan.cms.vo;

import java.time.LocalDateTime;

/**
 * 公司列表及公司信息视图。
 */
public class CompanyVO {

    private Long id;
    private String name;
    private Boolean defaultCompany;
    private String status;
    /** 当前用户在该公司的角色 */
    private String role;
    private Long memberCount;
    private LocalDateTime joinedAt;
    private Boolean current;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Boolean getDefaultCompany() {
        return defaultCompany;
    }

    public void setDefaultCompany(Boolean defaultCompany) {
        this.defaultCompany = defaultCompany;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Long getMemberCount() {
        return memberCount;
    }

    public void setMemberCount(Long memberCount) {
        this.memberCount = memberCount;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }

    public Boolean getCurrent() {
        return current;
    }

    public void setCurrent(Boolean current) {
        this.current = current;
    }
}
