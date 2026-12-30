package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ChangePasswordDTO;
import com.xinyuan.cms.dto.ProfileUpdateDTO;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.service.FileCleanupService;
import com.xinyuan.cms.service.ProfileService;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageRouter;
import com.xinyuan.cms.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 个人信息服务测试：资料修改、头像上传限制与密码修改。
 */
@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private StorageRouter storageRouter;

    @Mock
    private AuthService authService;

    @Mock
    private FileCleanupService fileCleanupService;

    @InjectMocks
    private ProfileService profileService;

    private FileStorageService localStorage;

    @BeforeEach
    void setUp() {
        localStorage = mock(FileStorageService.class);
        org.mockito.Mockito.lenient().when(storageRouter.active()).thenReturn(localStorage);
        org.mockito.Mockito.lenient().when(storageRouter.forType("local")).thenReturn(localStorage);
        org.mockito.Mockito.lenient().when(localStorage.type()).thenReturn("local");
    }

    @Test
    void updateProfile_shouldUpdateNicknameAndPhoneOnly() {
        User user = user();
        when(userMapper.selectById(7L)).thenReturn(user);
        when(userMapper.countByPhoneExcludingUser("13800138000", 7L)).thenReturn(0);
        when(userMapper.selectByUsername("13800138000")).thenReturn(null);
        ProfileUpdateDTO dto = new ProfileUpdateDTO();
        dto.setNickname("  小艾  ");
        dto.setPhone("13800138000");

        UserVO vo = profileService.updateProfile(7L, dto);

        assertEquals("小艾", vo.getNickname());
        assertEquals("13800138000", vo.getPhone());
        assertEquals("alice", vo.getUsername());
        verify(userMapper).updateProfile(7L, "小艾", "13800138000");
    }

    @Test
    void updateProfile_shouldRejectInvalidPhone() {
        when(userMapper.selectById(7L)).thenReturn(user());
        ProfileUpdateDTO dto = new ProfileUpdateDTO();
        dto.setPhone("12345");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.updateProfile(7L, dto));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(userMapper, never()).updateProfile(anyLong(), any(), any());
    }

    @Test
    void updateProfile_shouldRejectDuplicatePhone() {
        when(userMapper.selectById(7L)).thenReturn(user());
        when(userMapper.countByPhoneExcludingUser("13800138000", 7L)).thenReturn(1);
        ProfileUpdateDTO dto = new ProfileUpdateDTO();
        dto.setPhone("13800138000");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.updateProfile(7L, dto));
        assertEquals(ErrorCode.PHONE_DUPLICATE.getCode(), ex.getCode());
        verify(userMapper, never()).updateProfile(anyLong(), any(), any());
    }

    @Test
    void updateProfile_shouldAllowClearingPhone() {
        when(userMapper.selectById(7L)).thenReturn(user());
        ProfileUpdateDTO dto = new ProfileUpdateDTO();
        dto.setNickname("");
        dto.setPhone("");

        UserVO vo = profileService.updateProfile(7L, dto);

        assertEquals("alice", vo.getDisplayName());
        assertEquals(null, vo.getPhone());
        verify(userMapper).updateProfile(7L, null, null);
    }

    @Test
    void uploadAvatar_shouldRejectFileLargerThanOneMegabyte() {
        byte[] big = new byte[1024 * 1024 + 1];
        big[0] = (byte) 0x89;
        big[1] = 0x50;
        big[2] = 0x4E;
        big[3] = 0x47;
        big[4] = 0x0D;
        big[5] = 0x0A;
        big[6] = 0x1A;
        big[7] = 0x0A;
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.uploadAvatar(7L, file));
        assertEquals(ErrorCode.ATTACHMENT_TOO_LARGE.getCode(), ex.getCode());
        verify(storageRouter, never()).active();
    }

    @Test
    void uploadAvatar_shouldRejectNonImageExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.svg", "image/svg+xml",
                "<svg></svg>".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.uploadAvatar(7L, file));
        assertEquals(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED.getCode(), ex.getCode());
        verify(storageRouter, never()).active();
    }

    @Test
    void uploadAvatar_shouldRejectSpoofedImageContent() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png",
                "not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.uploadAvatar(7L, file));
        assertEquals(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED.getCode(), ex.getCode());
        verify(storageRouter, never()).active();
    }

    @Test
    void uploadAvatar_shouldStoreAndReplaceDefaultAvatar() {
        User user = user();
        when(userMapper.selectById(7L)).thenReturn(user);
        byte[] png = validPngHeader();
        MockMultipartFile file = new MockMultipartFile("file", "avatar.PNG", "image/png", png);

        UserVO vo = profileService.uploadAvatar(7L, file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(localStorage).store(any(InputStream.class), keyCaptor.capture(), eq("image/png"), eq((long) png.length));
        assertTrue(keyCaptor.getValue().startsWith("avatars/7/"));
        assertTrue(keyCaptor.getValue().endsWith(".png"));
        verify(userMapper).updateAvatar(eq(7L), eq("upload"), eq(keyCaptor.getValue()), eq("local"));
        verify(fileCleanupService).cleanupNewFileOnRollback("local", keyCaptor.getValue());
        assertTrue(vo.getAvatarUrl().startsWith("/api/profile/avatar?v="));
        verify(fileCleanupService, never()).scheduleDelete(anyString(), anyString());
    }

    @Test
    void uploadAvatar_shouldDeletePreviousUploadedAvatar() {
        User user = user();
        user.setAvatarType("upload");
        user.setAvatarKey("avatars/7/old.png");
        user.setAvatarStorageType("local");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockMultipartFile file = new MockMultipartFile("file", "new.jpg", "image/jpeg", validJpgHeader());

        profileService.uploadAvatar(7L, file);

        verify(fileCleanupService).scheduleDelete("local", "avatars/7/old.png");
        verify(fileCleanupService).cleanupNewFileOnRollback(eq("local"), anyString());
        verify(userMapper).updateAvatar(eq(7L), eq("upload"), anyString(), eq("local"));
    }

    @Test
    void loadAvatar_shouldReadBuiltInDefaultAvatar() throws Exception {
        User user = user();
        user.setAvatarKey("007");
        when(userMapper.selectById(7L)).thenReturn(user);

        ProfileService.AvatarStream avatar = profileService.loadAvatar(7L);

        byte[] head = avatar.inputStream().readNBytes(8);
        avatar.inputStream().close();
        assertArrayEquals(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}, head);
        assertEquals("image/png", avatar.contentType());
    }

    @Test
    void loadAvatar_shouldUseStoredTypeForUploadedAvatar() {
        User user = user();
        user.setAvatarType("upload");
        user.setAvatarKey("avatars/7/avatar.webp");
        user.setAvatarStorageType("oss");
        when(userMapper.selectById(7L)).thenReturn(user);
        FileStorageService oss = mock(FileStorageService.class);
        when(storageRouter.forType("oss")).thenReturn(oss);
        when(oss.load("avatars/7/avatar.webp")).thenReturn(InputStream.nullInputStream());

        ProfileService.AvatarStream avatar = profileService.loadAvatar(7L);

        assertNotNull(avatar.inputStream());
        assertEquals("image/webp", avatar.contentType());
        verify(oss).load("avatars/7/avatar.webp");
    }

    @Test
    void changePassword_shouldRejectWrongCurrentPassword() {
        User user = user();
        when(userMapper.selectById(7L)).thenReturn(user);
        ChangePasswordDTO dto = new ChangePasswordDTO();
        dto.setOldPassword("wrong-password");
        dto.setNewPassword("newpass123");
        dto.setConfirmPassword("newpass123");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> profileService.changePassword(7L, "current-token", dto));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(userMapper, never()).updatePassword(anyLong(), anyString());
        verify(authService, never()).logoutOtherSessions(anyLong(), any());
    }

    @Test
    void changePassword_shouldUpdateHashAndInvalidateOtherSessions() {
        User user = user();
        when(userMapper.selectById(7L)).thenReturn(user);
        ChangePasswordDTO dto = new ChangePasswordDTO();
        dto.setOldPassword("secret123");
        dto.setNewPassword("newpass123");
        dto.setConfirmPassword("newpass123");

        profileService.changePassword(7L, "current-token", dto);

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(userMapper).updatePassword(eq(7L), hashCaptor.capture());
        assertTrue(new BCryptPasswordEncoder().matches("newpass123", hashCaptor.getValue()));
        verify(authService).logoutOtherSessions(7L, "current-token");
    }

    private User user() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setNickname("Alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        user.setAvatarType("default");
        user.setAvatarKey("001");
        user.setStatus(1);
        return user;
    }

    private byte[] validPngHeader() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
    }

    private byte[] validJpgHeader() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x00};
    }
}
