package com.xinyuan.cms.security;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;

/**
 * 当前请求的活动公司上下文工具。
 */
public final class CurrentCompany {

    private CurrentCompany() {
    }

    public static AuthContext.CompanyContext requireCompany() {
        CurrentUser.requireUserId();
        AuthContext.CompanyContext company = AuthContext.get().company();
        if (company == null || company.id() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请先选择或创建公司");
        }
        return company;
    }

    public static Long requireCompanyId() {
        return requireCompany().id();
    }

    public static boolean isAdmin() {
        return requireCompany().isAdmin();
    }
}
