package com.xinyuan.cms.security;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.vo.UserVO;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 认证拦截器：
 * <ul>
 *   <li>/api/**：未登录返回业务码 40100 的 Result（由接口层统一处理）</li>
 *   <li>页面：未登录重定向到 /login，并携带 next 回跳地址</li>
 * </ul>
 * <p>令牌来源：Authorization: Bearer &lt;token&gt; 请求头，或 Cookie cms_token（页面场景）。</p>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String TOKEN_COOKIE = "cms_token";
    public static final String TOKEN_HEADER = "Authorization";

    private final AuthService authService;
    private final CompanyService companyService;

    public AuthInterceptor(AuthService authService, CompanyService companyService) {
        this.authService = authService;
        this.companyService = companyService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = resolveToken(request);
        UserVO user = authService.currentUser(token);
        if (user != null) {
            AuthContext.CompanyContext company = companyService.resolveContext(user.getId());
            AuthContext.set(new AuthContext.CurrentUser(user.getId(), user.getUsername(), user.getNickname(),
                    user.getPhone(), user.getAvatarUrl(), token, company));
            request.setAttribute(CsrfInterceptor.CSRF_TOKEN_ATTRIBUTE, authService.csrfToken(token));
            return true;
        }

        String path = request.getRequestURI();
        if (path.startsWith("/api/")) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMessage());
        }

        String query = request.getQueryString();
        String target = path + (query == null || query.isBlank() ? "" : "?" + query);
        String encoded = java.net.URLEncoder.encode(target, java.nio.charset.StandardCharsets.UTF_8);
        response.sendRedirect("/login?next=" + encoded);
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    /**
     * 解析令牌：优先请求头 Authorization: Bearer，其次 Cookie。
     */
    public static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(TOKEN_HEADER);
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (TOKEN_COOKIE.equals(cookie.getName())) {
                    String value = cookie.getValue();
                    if (value != null && !value.isBlank()) {
                        return value;
                    }
                }
            }
        }
        return null;
    }
}
