package com.xinyuan.cms;

import com.xinyuan.cms.security.AuthCookieService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 登录 Cookie 安全属性测试。
 */
class AuthCookieServiceTest {

    @Test
    void writeLoginCookie_shouldSetSecureHttpOnlySameSiteAndMaxAge() {
        AuthCookieService cookieService = new AuthCookieService(true, 43200000L);
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieService.writeLoginCookie(response, "tok-123");

        String header = response.getHeader("Set-Cookie");
        assertTrue(header.contains("cms_token=tok-123"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("Secure"));
        assertTrue(header.contains("SameSite=Lax"));
        assertTrue(header.contains("Max-Age=43200"));
        assertTrue(header.contains("Path=/"));
    }

    @Test
    void clearCookie_shouldExpireCookieAndKeepSecurityAttributes() {
        AuthCookieService cookieService = new AuthCookieService(true, 43200000L);
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieService.clearCookie(response);

        String header = response.getHeader("Set-Cookie");
        assertTrue(header.contains("cms_token="));
        assertTrue(header.contains("Max-Age=0"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("Secure"));
        assertTrue(header.contains("SameSite=Lax"));
    }
}
