package com.xinyuan.cms.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 转让管理员身份请求。
 */
public class TransferAdminDTO {

    @NotNull(message = "请选择接收管理员身份的成员")
    private Long userId;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
}
