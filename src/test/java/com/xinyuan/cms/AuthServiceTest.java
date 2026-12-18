package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 认证服务单元测试（Mock Mapper，不起 Spring 容器）。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userMapper, 43200000L);
    }

    @Test
    void register_shouldInsertHashedPassword() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("  alice  ");
        dto.setPassword("secret123");
        dto.setNickname("爱丽丝");
        when(userMapper.countByUsername("alice")).thenReturn(0);

        UserVO vo = authService.register(dto);

        assertEquals("alice", vo.getUsername());
        assertEquals("爱丽丝", vo.getNickname());
        verify(userMapper).insert(any(User.class));
        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        assertEquals("alice", captor.getValue().getUsername());
        org.junit.jupiter.api.Assertions.assertNotEquals("secret123", captor.getValue().getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(captor.getValue().getPasswordHash().startsWith("$2"));
        assertEquals(1, captor.getValue().getStatus());
    }

    @Test
    void register_duplicateUsername_shouldThrow() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        when(userMapper.countByUsername("alice")).thenReturn(1);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.register(dto));
        assertEquals(ErrorCode.USERNAME_DUPLICATE.getCode(), ex.getCode());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void register_shortPassword_shouldThrow() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("alice");
        dto.setPassword("123");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.register(dto));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
    }

    @Test
    void login_success_shouldReturnTokenAndUser() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("secret123"));
        user.setStatus(1);
        when(userMapper.selectByUsername("alice")).thenReturn(user);
        when(userMapper.selectById(7L)).thenReturn(user);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        AuthService.LoginResult result = authService.login(dto);

        assertNotNull(result.getToken());
        assertEquals("alice", result.getUser().getUsername());
        verify(userMapper).updateLastLoginTime(7L);

        UserVO current = authService.currentUser(result.getToken());
        assertNotNull(current);
        assertEquals(7L, current.getId());
        assertNotNull(authService.currentUser(result.getToken()));
        verify(userMapper, org.mockito.Mockito.atLeastOnce()).selectById(7L);
    }

    @Test
    void login_wrongPassword_shouldThrowInvalidCredentials() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("secret123"));
        user.setStatus(1);
        when(userMapper.selectByUsername("alice")).thenReturn(user);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("wrong");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(dto));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), ex.getCode());
    }

    @Test
    void login_unknownUser_shouldThrowInvalidCredentials() {
        when(userMapper.selectByUsername("nobody")).thenReturn(null);
        LoginDTO dto = new LoginDTO();
        dto.setUsername("nobody");
        dto.setPassword("whatever");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(dto));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), ex.getCode());
    }

    @Test
    void login_disabledUser_shouldThrow() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("secret123"));
        user.setStatus(0);
        when(userMapper.selectByUsername("alice")).thenReturn(user);
        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(dto));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), ex.getCode());
    }

    @Test
    void logout_shouldInvalidateToken() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("secret123"));
        user.setStatus(1);
        when(userMapper.selectByUsername("alice")).thenReturn(user);
        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("secret123");
        String token = authService.login(dto).getToken();

        authService.logout(token);

        assertNull(authService.currentUser(token));
    }

    @Test
    void currentUser_withInvalidToken_shouldReturnNull() {
        assertNull(authService.currentUser(null));
        assertNull(authService.currentUser(""));
        assertNull(authService.currentUser("not-a-real-token"));
    }
}
