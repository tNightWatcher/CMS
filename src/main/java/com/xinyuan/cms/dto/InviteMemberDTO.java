package com.xinyuan.cms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员邀请成员请求：按用户名或手机号查找已注册用户。
 */
public class InviteMemberDTO {

    @NotBlank(message = "请输入用户名或手机号")
    @Size(max = 64, message = "用户名或手机号过长")
    private String account;

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }
}
