package com.xinyuan.cms.vo;

import java.time.LocalDateTime;

/**
 * 消息中心列表视图。公司邀请额外携带关联邀请的展示信息。
 */
public class MessageVO {

    private Long id;
    private String type;
    private String title;
    private String content;
    private String businessType;
    private Long businessId;
    private String actionUrl;
    private LocalDateTime readAt;
    private LocalDateTime createTime;

    /** 公司邀请业务信息（仅 COMPANY_INVITATION 消息有值） */
    private String invitationStatus;
    private LocalDateTime invitationExpiresAt;
    private Long invitationCompanyId;
    private String invitationCompanyName;
    private String inviterUsername;
    private String inviterDisplayName;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBusinessType() {
        return businessType;
    }

    public void setBusinessType(String businessType) {
        this.businessType = businessType;
    }

    public Long getBusinessId() {
        return businessId;
    }

    public void setBusinessId(Long businessId) {
        this.businessId = businessId;
    }

    public String getActionUrl() {
        return actionUrl;
    }

    public void setActionUrl(String actionUrl) {
        this.actionUrl = actionUrl;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getInvitationStatus() {
        return invitationStatus;
    }

    public void setInvitationStatus(String invitationStatus) {
        this.invitationStatus = invitationStatus;
    }

    public LocalDateTime getInvitationExpiresAt() {
        return invitationExpiresAt;
    }

    public void setInvitationExpiresAt(LocalDateTime invitationExpiresAt) {
        this.invitationExpiresAt = invitationExpiresAt;
    }

    public Long getInvitationCompanyId() {
        return invitationCompanyId;
    }

    public void setInvitationCompanyId(Long invitationCompanyId) {
        this.invitationCompanyId = invitationCompanyId;
    }

    public String getInvitationCompanyName() {
        return invitationCompanyName;
    }

    public void setInvitationCompanyName(String invitationCompanyName) {
        this.invitationCompanyName = invitationCompanyName;
    }

    public String getInviterUsername() {
        return inviterUsername;
    }

    public void setInviterUsername(String inviterUsername) {
        this.inviterUsername = inviterUsername;
    }

    public String getInviterDisplayName() {
        return inviterDisplayName;
    }

    public void setInviterDisplayName(String inviterDisplayName) {
        this.inviterDisplayName = inviterDisplayName;
    }

    public boolean isRead() {
        return readAt != null;
    }
}
