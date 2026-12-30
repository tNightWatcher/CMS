package com.xinyuan.cms;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.AuthApiController;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.security.AuthCookieService;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.vo.UserVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 认证接口控制器单元测试。
 */
@ExtendWith(MockitoExtension.class)
class AuthApiControllerTest {

    @Mock
    private AuthService authService;

    private AuthApiController controller() {
        return new AuthApiController(authService, new AuthCookieService(false, 43200000L));
    }

    @Test
    void register_shouldReturnUser() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("alice");
        when(authService.register(any(RegisterDTO.class))).thenReturn(vo);

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        Result<UserVO> result = controller().register(dto);

        assertEquals(0, result.getCode());
        assertEquals("alice", result.getData().getUsername());
    }

    @Test
    void login_shouldReturnTokenAndSetCookie() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("alice");
        when(authService.login(any(LoginDTO.class), any())).thenReturn(new AuthService.LoginResult("tok-123", vo));
        when(authService.csrfToken("tok-123")).thenReturn("csrf-123");

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Result<Map<String, Object>> result = controller().login(dto, request, response);

        assertEquals(0, result.getCode());
        assertEquals("tok-123", result.getData().get("token"));
        assertEquals("csrf-123", result.getData().get("csrfToken"));
        assertNotNull(result.getData().get("user"));
        String setCookie = response.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("cms_token=tok-123"));
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("HttpOnly"));
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("SameSite=Lax"));
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("Max-Age=43200"));
    }

    @Test
    void logout_shouldClearCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer tok-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Result<Void> result = controller().logout(request, response);

        assertEquals(0, result.getCode());
        verify(authService).logout("tok-123");
        String setCookie = response.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("cms_token="));
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("Max-Age=0"));
    }

    @Test
    void me_withoutLogin_shouldReturnNullData() {
        Result<UserVO> result = controller().me(new MockHttpServletRequest());
        assertEquals(0, result.getCode());
        assertNull(result.getData());
    }

    @Test
    void me_withLogin_shouldReturnPhoneAndAvatar() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("alice");
        vo.setNickname("Alice");
        vo.setPhone("13800138000");
        vo.setAvatarUrl("/api/profile/avatar?v=test");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer tok-123");
        when(authService.currentUser("tok-123")).thenReturn(vo);

        Result<UserVO> result = controller().me(request);

        assertEquals(0, result.getCode());
        assertEquals("13800138000", result.getData().getPhone());
        assertEquals("/api/profile/avatar?v=test", result.getData().getAvatarUrl());
        assertEquals("Alice", result.getData().getDisplayName());
    }
}
