package com.xinyuan.cms.security;

/**
 * 当前请求的登录上下文（ThreadLocal），由 {@link AuthInterceptor} 在请求进入时写入、结束时清理。
 * <p>供接口层（/api/**）与页面层读取当前登录用户；不依赖 HttpSession 页面态数据。</p>
 */
public final class AuthContext {

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 当前登录用户（不含密码等敏感字段）。
     */
    public record CurrentUser(Long id, String username, String nickname, String phone, String avatarUrl, String token,
                              CompanyContext company) {
        public CurrentUser(Long id, String username, String nickname, String token) {
            this(id, username, nickname, null, null, token, null);
        }

        public CurrentUser(Long id, String username, String nickname, String phone, String avatarUrl, String token) {
            this(id, username, nickname, phone, avatarUrl, token, null);
        }

        public CurrentUser(Long id, String username, String nickname, String token, CompanyContext company) {
            this(id, username, nickname, null, null, token, company);
        }

        public String displayName() {
            return nickname == null || nickname.isBlank() ? username : nickname;
        }
    }

    /**
     * 当前请求的活动公司上下文。
     */
    public record CompanyContext(Long id, String name, String role, boolean defaultCompany) {
        public boolean isAdmin() {
            return "ADMIN".equals(role);
        }
    }
}
