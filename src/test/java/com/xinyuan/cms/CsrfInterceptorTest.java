package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.security.CsrfInterceptor;
import com.xinyuan.cms.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * CSRF 拦截器测试。
 */
@ExtendWith(MockitoExtension.class)
class CsrfInterceptorTest {

    @Mock
    private AuthService authService;
    @InjectMocks
    private CsrfInterceptor interceptor;

    @Test
    void safeGetRequest_shouldNotRequireToken() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/invoices");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        verifyNoInteractions(authService);
    }

    @Test
    void bearerRequest_shouldNotRequireCsrfToken() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/invoices");
        request.addHeader("Authorization", "Bearer api-token");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        verifyNoInteractions(authService);
    }

    @Test
    void cookieRequestWithoutCsrfToken_shouldBeRejected() {
        MockHttpServletRequest request = cookiePost();
        when(authService.csrfToken("cookie-token")).thenReturn("expected-csrf");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertErrorCode(ex);
    }

    @Test
    void cookieRequestWithMismatchedCsrfToken_shouldBeRejected() {
        MockHttpServletRequest request = cookiePost();
        request.addHeader(CsrfInterceptor.CSRF_HEADER, "wrong-csrf");
        when(authService.csrfToken("cookie-token")).thenReturn("expected-csrf");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertErrorCode(ex);
    }

    @Test
    void cookieRequestWithValidCsrfHeader_shouldPass() {
        MockHttpServletRequest request = cookiePost();
        request.addHeader(CsrfInterceptor.CSRF_HEADER, "expected-csrf");
        when(authService.csrfToken("cookie-token")).thenReturn("expected-csrf");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void nativePostForm_shouldAcceptCsrfParameter() {
        MockHttpServletRequest request = cookiePost();
        request.setParameter(CsrfInterceptor.CSRF_PARAM, "expected-csrf");
        when(authService.csrfToken("cookie-token")).thenReturn("expected-csrf");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    private MockHttpServletRequest cookiePost() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/invoices");
        request.setCookies(new Cookie("cms_token", "cookie-token"));
        return request;
    }

    private void assertErrorCode(BusinessException ex) {
        org.junit.jupiter.api.Assertions.assertEquals(ErrorCode.CSRF_INVALID.getCode(), ex.getCode());
    }
}
