package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.ChangePasswordDTO;
import com.xinyuan.cms.dto.ProfileUpdateDTO;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.security.CurrentUser;
import com.xinyuan.cms.service.ProfileService;
import com.xinyuan.cms.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 个人信息接口（/api/profile）：头像、昵称、手机号与密码修改。
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileApiController {

    private final ProfileService profileService;

    public ProfileApiController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public Result<UserVO> profile() {
        return Result.ok(profileService.getProfile(CurrentUser.requireUserId()));
    }

    /**
     * 修改昵称、手机号；用户名不可修改。
     */
    @PutMapping
    public Result<UserVO> update(@Valid @RequestBody ProfileUpdateDTO dto) {
        return Result.ok(profileService.updateProfile(CurrentUser.requireUserId(), dto));
    }

    /**
     * 上传头像并覆盖旧头像（图片格式，≤ 1MB）。
     */
    @PostMapping("/avatar")
    public Result<UserVO> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return Result.ok(profileService.uploadAvatar(CurrentUser.requireUserId(), file));
    }

    /**
     * 当前用户头像（默认头像或上传的头像）。
     */
    @GetMapping("/avatar")
    public ResponseEntity<InputStreamResource> avatar() {
        ProfileService.AvatarStream avatar = profileService.loadAvatar(CurrentUser.requireUserId());
        MediaType mediaType = MediaType.parseMediaType(avatar.contentType());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(avatar.inputStream()));
    }

    /**
     * 修改密码：校验当前密码，成功后保留当前会话并使其它会话失效。
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        AuthContext.CurrentUser current = AuthContext.get();
        Long userId = CurrentUser.requireUserId();
        String token = current == null ? null : current.token();
        profileService.changePassword(userId, token, dto);
        return Result.ok();
    }
}
