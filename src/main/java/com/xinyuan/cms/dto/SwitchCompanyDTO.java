package com.xinyuan.cms.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 切换当前公司请求。
 */
public class SwitchCompanyDTO {

    @NotNull(message = "companyId 不能为空")
    private Long companyId;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }
}
