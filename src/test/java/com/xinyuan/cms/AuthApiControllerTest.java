package com.xinyuan.cms;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.AuthApiController;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.vo.UserVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

    @InjectMocks
    private AuthApiController controller;

    @Test
    void register_shouldReturnUser() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("alice");
        when(authService.register(any(RegisterDTO.class))).thenReturn(vo);

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        Result<UserVO> result = controller.register(dto);

        assertEquals(0, result.getCode());
        assertEquals("alice", result.getData().getUsername());
    }

    @Test
    void login_shouldReturnTokenAndSetCookie() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("alice");
        when(authService.login(any(LoginDTO.class))).thenReturn(new AuthService.LoginResult("tok-123", vo));

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        Result<Map<String, Object>> result = controller.login(dto, response);

        assertEquals(0, result.getCode());
        assertEquals("tok-123", result.getData().get("token"));
        assertNotNull(result.getData().get("user"));
        assertNotNull(response.getCookie("cms_token"));
        assertEquals("tok-123", response.getCookie("cms_token").getValue());
        org.junit.jupiter.api.Assertions.assertTrue(response.getCookie("cms_token").isHttpOnly());
    }

    @Test
    void logout_shouldClearCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer tok-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Result<Void> result = controller.logout(request, response);

        assertEquals(0, result.getCode());
        verify(authService).logout("tok-123");
        assertNotNull(response.getCookie("cms_token"));
        assertEquals(0, response.getCookie("cms_token").getMaxAge());
    }

    @Test
    void me_withoutLogin_shouldReturnNullData() {
        Result<UserVO> result = controller.me();
        assertEquals(0, result.getCode());
        assertNull(result.getData());
    }

    @Test
    void me_withLogin_shouldReturnPhoneAndAvatar() {
        AuthContext.set(new AuthContext.CurrentUser(1L, "alice", "Alice", "13800138000",
                "/api/profile/avatar?v=test", "tok-123"));
        try {
            Result<UserVO> result = controller.me();
            assertEquals(0, result.getCode());
            assertEquals("13800138000", result.getData().getPhone());
            assertEquals("/api/profile/avatar?v=test", result.getData().getAvatarUrl());
            assertEquals("Alice", result.getData().getDisplayName());
        } finally {
            AuthContext.clear();
        }
    }
}
