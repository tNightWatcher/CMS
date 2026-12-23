package com.xinyuan.cms.entity;

import java.time.LocalDateTime;

/**
 * 系统用户表实体（登录注册）。
 */
public class User {

    private Long id;
    /** 登录账号（唯一） */
    private String username;
    /** 密码哈希（BCrypt） */
    private String passwordHash;
    /** 昵称/显示名 */
    private String nickname;
    /** 手机号（唯一，可用于登录） */
    private String phone;
    /** 头像类型：default 系统默认 / upload 用户上传 */
    private String avatarType;
    /** 默认头像编号或上传头像的存储 Key */
    private String avatarKey;
    /** 上传头像的存储方式：local / oss */
    private String avatarStorageType;
    /** 注册时创建的默认公司 ID（不可变） */
    private Long defaultCompanyId;
    /** 当前所在公司 ID */
    private Long currentCompanyId;
    /** 状态：1 正常 / 0 禁用 */
    private Integer status;
    /** 最近登录时间 */
    private LocalDateTime lastLoginTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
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

    public String getAvatarType() {
        return avatarType;
    }

    public void setAvatarType(String avatarType) {
        this.avatarType = avatarType;
    }

    public String getAvatarKey() {
        return avatarKey;
    }

    public void setAvatarKey(String avatarKey) {
        this.avatarKey = avatarKey;
    }

    public String getAvatarStorageType() {
        return avatarStorageType;
    }

    public void setAvatarStorageType(String avatarStorageType) {
        this.avatarStorageType = avatarStorageType;
    }

    public Long getDefaultCompanyId() {
        return defaultCompanyId;
    }

    public void setDefaultCompanyId(Long defaultCompanyId) {
        this.defaultCompanyId = defaultCompanyId;
    }

    public Long getCurrentCompanyId() {
        return currentCompanyId;
    }

    public void setCurrentCompanyId(Long currentCompanyId) {
        this.currentCompanyId = currentCompanyId;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(LocalDateTime lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
