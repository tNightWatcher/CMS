package com.xinyuan.cms.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 登录 Cookie 统一下发/清理组件，固定 HttpOnly + SameSite=Lax，并支持生产开启 Secure。
 */
@Component
public class AuthCookieService {

    private final boolean secure;
    private final Duration tokenTtl;

    public AuthCookieService(@Value("${app.auth.cookie-secure:false}") boolean secure,
                             @Value("${app.auth.token-ttl-millis:43200000}") long tokenTtlMillis) {
        this.secure = secure;
        this.tokenTtl = Duration.ofMillis(tokenTtlMillis);
    }

    public void writeLoginCookie(HttpServletResponse response, String token) {
        writeCookie(response, token, tokenTtl);
    }

    public void clearCookie(HttpServletResponse response) {
        writeCookie(response, "", Duration.ZERO);
    }

    private void writeCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(AuthInterceptor.TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
