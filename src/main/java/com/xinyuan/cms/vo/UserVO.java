package com.xinyuan.cms.vo;

/**
 * 当前登录用户信息（不包含密码哈希）。
 */
public class UserVO {

    private Long id;
    private String username;
    private String nickname;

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

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    /** 显示名：优先昵称，否则账号 */
    public String getDisplayName() {
        return nickname == null || nickname.isBlank() ? username : nickname;
    }
}
