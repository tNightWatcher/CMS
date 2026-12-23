package com.xinyuan.cms;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.ProfileApiController;
import com.xinyuan.cms.dto.ChangePasswordDTO;
import com.xinyuan.cms.dto.ProfileUpdateDTO;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.ProfileService;
import com.xinyuan.cms.vo.UserVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 个人信息接口测试。
 */
@ExtendWith(MockitoExtension.class)
class ProfileApiControllerTest {

    @Mock
    private ProfileService profileService;

    private ProfileApiController controller() {
        return new ProfileApiController(profileService);
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    private void login() {
        AuthContext.set(new AuthContext.CurrentUser(7L, "alice", "Alice", "13800138000",
                "/api/profile/avatar?v=test", "current-token"));
    }

    @Test
    void update_shouldDelegateForCurrentUser() {
        login();
        ProfileUpdateDTO dto = new ProfileUpdateDTO();
        dto.setNickname("小艾");
        UserVO vo = new UserVO();
        vo.setId(7L);
        vo.setNickname("小艾");
        when(profileService.updateProfile(7L, dto)).thenReturn(vo);

        Result<UserVO> result = controller().update(dto);

        assertEquals(0, result.getCode());
        assertEquals("小艾", result.getData().getNickname());
        verify(profileService).updateProfile(7L, dto);
    }

    @Test
    void uploadAvatar_shouldDelegateForCurrentUser() {
        login();
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        UserVO vo = new UserVO();
        vo.setId(7L);
        vo.setAvatarUrl("/api/profile/avatar?v=new");
        when(profileService.uploadAvatar(7L, file)).thenReturn(vo);

        Result<UserVO> result = controller().uploadAvatar(file);

        assertEquals(0, result.getCode());
        assertEquals("/api/profile/avatar?v=new", result.getData().getAvatarUrl());
        verify(profileService).uploadAvatar(7L, file);
    }

    @Test
    void avatar_shouldReturnImageWithNoSniff() throws Exception {
        login();
        when(profileService.loadAvatar(7L)).thenReturn(
                new ProfileService.AvatarStream(new ByteArrayInputStream(new byte[]{1, 2, 3}), "image/png"));

        ResponseEntity<InputStreamResource> response = controller().avatar();

        assertEquals("image/png", response.getHeaders().getContentType().toString());
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        assertNotNull(response.getBody());
        assertEquals(3, response.getBody().getInputStream().readAllBytes().length);
    }

    @Test
    void changePassword_shouldPassCurrentSessionToken() {
        login();
        ChangePasswordDTO dto = new ChangePasswordDTO();
        dto.setOldPassword("secret123");
        dto.setNewPassword("newpass123");
        dto.setConfirmPassword("newpass123");

        Result<Void> result = controller().changePassword(dto);

        assertEquals(0, result.getCode());
        verify(profileService).changePassword(7L, "current-token", dto);
    }
}
