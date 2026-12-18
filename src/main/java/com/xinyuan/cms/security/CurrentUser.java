package com.xinyuan.cms.security;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;

/**
 * 当前登录用户上下文工具：从 {@link AuthContext} 取当前用户 ID。
 * <p>Service 层用于数据隔离：所有查询按当前用户过滤，写入时记录归属。</p>
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    /**
     * 当前登录用户 ID；未登录时抛 40100。
     */
    public static Long requireUserId() {
        AuthContext.CurrentUser user = AuthContext.get();
        if (user == null || user.id() == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMessage());
        }
        return user.id();
    }

    /**
     * 当前登录用户 ID；未登录返回 null（仅用于兼容测试场景）。
     */
    public static Long userIdOrNull() {
        AuthContext.CurrentUser user = AuthContext.get();
        return user == null ? null : user.id();
    }
}
