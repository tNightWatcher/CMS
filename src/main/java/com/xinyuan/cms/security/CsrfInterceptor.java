package com.xinyuan.cms.security;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

/**
 * Cookie 会话请求的 CSRF 同步令牌校验。
 * Authorization: Bearer 请求不依赖浏览器自动携带凭证，因此不做 CSRF 校验。
 */
@Component
public class CsrfInterceptor implements HandlerInterceptor {

    public static final String CSRF_TOKEN_ATTRIBUTE = "cms.csrfToken";
    public static final String CSRF_HEADER = "X-CSRF-Token";
    public static final String CSRF_PARAM = "_csrf";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final AuthService authService;

    public CsrfInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SAFE_METHODS.contains(request.getMethod().toUpperCase())) {
            return true;
        }
        String authorization = request.getHeader(AuthInterceptor.TOKEN_HEADER);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return true;
        }
        String sessionToken = AuthInterceptor.resolveToken(request);
        if (sessionToken == null) {
            return true;
        }
        String expected = authService.csrfToken(sessionToken);
        String provided = request.getHeader(CSRF_HEADER);
        if (provided == null || provided.isBlank()) {
            provided = request.getParameter(CSRF_PARAM);
        }
        if (expected == null || provided == null
                || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(ErrorCode.CSRF_INVALID);
        }
        return true;
    }
}
