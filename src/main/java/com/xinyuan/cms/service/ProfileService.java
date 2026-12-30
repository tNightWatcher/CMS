package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ChangePasswordDTO;
import com.xinyuan.cms.dto.ProfileUpdateDTO;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageException;
import com.xinyuan.cms.storage.StorageRouter;
import com.xinyuan.cms.vo.UserVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 个人信息服务：头像、昵称、手机号与密码修改。
 */
@Service
public class ProfileService {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

    public static final long MAX_AVATAR_BYTES = 1024L * 1024L;

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Set<String> AVATAR_EXTENSIONS =
            Set.of(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");
    private static final Map<String, String> AVATAR_CONTENT_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".gif", "image/gif",
            ".bmp", "image/bmp",
            ".webp", "image/webp"
    );

    private final UserMapper userMapper;
    private final StorageRouter storageRouter;
    private final AuthService authService;
    private final FileCleanupService fileCleanupService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public ProfileService(UserMapper userMapper, StorageRouter storageRouter, AuthService authService,
                          FileCleanupService fileCleanupService) {
        this.userMapper = userMapper;
        this.storageRouter = storageRouter;
        this.authService = authService;
        this.fileCleanupService = fileCleanupService;
    }

    public UserVO getProfile(Long userId) {
        return UserVO.from(requireUser(userId));
    }

    /**
     * 修改昵称和手机号；用户名不在可修改字段中。
     */
    @Transactional
    public UserVO updateProfile(Long userId, ProfileUpdateDTO dto) {
        if (dto == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求参数不能为空");
        }
        User user = requireUser(userId);
        String nickname = normalizeNullable(dto.getNickname());
        if (nickname != null && nickname.length() > 64) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "昵称不能超过 64 位");
        }
        String phone = normalizeNullable(dto.getPhone());
        if (phone != null) {
            if (!PHONE_PATTERN.matcher(phone).matches()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "手机号格式不正确");
            }
            if (userMapper.countByPhoneExcludingUser(phone, userId) > 0) {
                throw new BusinessException(ErrorCode.PHONE_DUPLICATE);
            }
            User usernameOwner = userMapper.selectByUsername(phone);
            if (usernameOwner != null && !usernameOwner.getId().equals(userId)) {
                throw new BusinessException(ErrorCode.PHONE_DUPLICATE);
            }
        }
        userMapper.updateProfile(userId, nickname, phone);
        user.setNickname(nickname);
        user.setPhone(phone);
        log.info("个人信息修改成功, userId={}", userId);
        return UserVO.from(user);
    }

    /**
     * 上传并覆盖头像。仅允许常见图片格式，文件大小不超过 1MB。
     */
    @Transactional
    public UserVO uploadAvatar(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要上传的头像");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new BusinessException(ErrorCode.ATTACHMENT_TOO_LARGE, "头像大小不能超过 1MB");
        }
        String originalName = file.getOriginalFilename();
        String ext = extensionOf(originalName);
        if (!AVATAR_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED,
                    "头像仅支持 JPG、PNG、GIF、BMP、WEBP 图片");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "头像读取失败");
        }
        if (content.length == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要上传的头像");
        }
        if (content.length > MAX_AVATAR_BYTES) {
            throw new BusinessException(ErrorCode.ATTACHMENT_TOO_LARGE, "头像大小不能超过 1MB");
        }
        if (!hasValidImageSignature(ext, content)) {
            throw new BusinessException(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED, "文件内容不是有效的图片");
        }

        User user = requireUser(userId);
        FileStorageService storage = storageRouter.active();
        String key = "avatars/" + userId + "/" + UUID.randomUUID() + ext;
        String contentType = AVATAR_CONTENT_TYPES.get(ext);
        try (InputStream in = new ByteArrayInputStream(content)) {
            storage.store(in, key, contentType, content.length);
        } catch (StorageException e) {
            log.error("头像保存失败, userId={}", userId, e);
            throw new BusinessException(ErrorCode.STORAGE_ERROR, "头像保存失败: " + e.getMessage());
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.STORAGE_ERROR, "头像保存失败");
        }
        fileCleanupService.cleanupNewFileOnRollback(storage.type(), key);

        String oldType = user.getAvatarType();
        String oldKey = user.getAvatarKey();
        String oldStorageType = user.getAvatarStorageType();
        userMapper.updateAvatar(userId, AuthService.AVATAR_TYPE_UPLOAD, key, storage.type());
        if (AuthService.AVATAR_TYPE_UPLOAD.equals(oldType) && oldKey != null) {
            fileCleanupService.scheduleDelete(oldStorageType, oldKey);
        }
        user.setAvatarType(AuthService.AVATAR_TYPE_UPLOAD);
        user.setAvatarKey(key);
        user.setAvatarStorageType(storage.type());
        log.info("头像上传成功, userId={}, storageType={}", userId, storage.type());
        return UserVO.from(user);
    }

    /**
     * 读取当前用户头像：系统默认头像来自内置图片，上传头像按原存储方式读取。
     */
    public AvatarStream loadAvatar(Long userId) {
        User user = requireUser(userId);
        if (AuthService.AVATAR_TYPE_UPLOAD.equals(user.getAvatarType())
                && user.getAvatarKey() != null && !user.getAvatarKey().isBlank()) {
            String contentType = AVATAR_CONTENT_TYPES.getOrDefault(extensionOf(user.getAvatarKey()),
                    "application/octet-stream");
            try {
                InputStream in = storageRouter.forType(user.getAvatarStorageType()).load(user.getAvatarKey());
                return new AvatarStream(in, contentType);
            } catch (StorageException e) {
                log.error("头像读取失败, userId={}", userId, e);
                throw new BusinessException(ErrorCode.STORAGE_ERROR, "头像读取失败");
            }
        }
        int index = defaultAvatarIndex(user.getAvatarKey());
        String path = "static/images/avatars/default/avatar-" + String.format("%03d", index) + ".png";
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            log.error("内置默认头像不存在: {}", path);
            throw new BusinessException(ErrorCode.NOT_FOUND, "默认头像不存在");
        }
        try {
            return new AvatarStream(resource.getInputStream(), "image/png");
        } catch (IOException e) {
            log.error("内置默认头像读取失败: {}", path, e);
            throw new BusinessException(ErrorCode.NOT_FOUND, "默认头像不存在");
        }
    }

    /**
     * 校验当前密码后更新密码，并让该用户的其它会话失效。
     */
    @Transactional
    public void changePassword(Long userId, String currentToken, ChangePasswordDTO dto) {
        if (dto == null || isBlank(dto.getOldPassword()) || isBlank(dto.getNewPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "密码不能为空");
        }
        String newPassword = dto.getNewPassword();
        if (newPassword.length() < 6 || newPassword.length() > 64) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "新密码长度需为 6~64 位");
        }
        if (!newPassword.equals(dto.getConfirmPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "两次输入的新密码不一致");
        }
        User user = requireUser(userId);
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前密码不正确");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "新密码不能与当前密码相同");
        }
        userMapper.updatePassword(userId, passwordEncoder.encode(newPassword));
        authService.logoutOtherSessions(userId, currentToken);
        log.info("密码修改成功, userId={}", userId);
    }

    private User requireUser(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizeNullable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0) {
            return "";
        }
        return filename.substring(dot).toLowerCase(Locale.ROOT);
    }

    private static boolean hasValidImageSignature(String ext, byte[] content) {
        switch (ext) {
            case ".jpg":
            case ".jpeg":
                return content.length >= 3
                        && (content[0] & 0xFF) == 0xFF
                        && (content[1] & 0xFF) == 0xD8
                        && (content[2] & 0xFF) == 0xFF;
            case ".png":
                return content.length >= 8
                        && (content[0] & 0xFF) == 0x89
                        && content[1] == 0x50 && content[2] == 0x4E && content[3] == 0x47
                        && content[4] == 0x0D && content[5] == 0x0A && content[6] == 0x1A && content[7] == 0x0A;
            case ".gif":
                return content.length >= 6
                        && content[0] == 'G' && content[1] == 'I' && content[2] == 'F' && content[3] == '8'
                        && (content[4] == '7' || content[4] == '9') && content[5] == 'a';
            case ".bmp":
                return content.length >= 2 && content[0] == 'B' && content[1] == 'M';
            case ".webp":
                return content.length >= 12
                        && content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                        && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P';
            default:
                return false;
        }
    }

    private static int defaultAvatarIndex(String key) {
        if (key == null || !key.matches("\\d{3}")) {
            return 1;
        }
        int index = Integer.parseInt(key);
        return index >= 1 && index <= AuthService.DEFAULT_AVATAR_COUNT ? index : 1;
    }

    /**
     * 头像内容流及响应类型。
     */
    public record AvatarStream(InputStream inputStream, String contentType) {
    }
}
