package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.User;

/**
 * 当前登录用户信息（不包含密码哈希）。
 */
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String avatarUrl;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        String version = (user.getAvatarType() == null ? "" : user.getAvatarType()) + ":"
                + (user.getAvatarKey() == null ? "" : user.getAvatarKey());
        vo.setAvatarUrl("/api/profile/avatar?v=" + Integer.toUnsignedString(version.hashCode(), 36));
        return vo;
    }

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

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    /** 显示名：优先昵称，否则账号 */
    public String getDisplayName() {
        return nickname == null || nickname.isBlank() ? username : nickname;
    }
}
