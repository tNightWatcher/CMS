package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.security.AuthInterceptor;
import com.xinyuan.cms.service.AuthService;
import com.xinyuan.cms.vo.UserVO;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证 REST 接口（/api/auth）：注册、登录、退出、当前用户。
 * <p>登录成功后同时下发 HttpOnly Cookie（cms_token），便于页面场景直接携带；
 * 前后端分离场景可从返回体中取 token 走 Authorization: Bearer。</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private final AuthService authService;

    public AuthApiController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 注册：账号唯一，密码 BCrypt 哈希存储。
     */
    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.ok(authService.register(dto));
    }

    /**
     * 登录（账号密码）。
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginDTO dto, HttpServletResponse response) {
        AuthService.LoginResult result = authService.login(dto);
        writeTokenCookie(response, result.getToken(), -1);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", result.getToken());
        data.put("user", result.getUser());
        return Result.ok(data);
    }

    /**
     * 退出登录：清除令牌与 Cookie。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = AuthInterceptor.resolveToken(request);
        authService.logout(token);
        writeTokenCookie(response, "", 0);
        return Result.ok();
    }

    /**
     * 当前登录用户。
     */
    @GetMapping("/me")
    public Result<UserVO> me() {
        AuthContext.CurrentUser current = AuthContext.get();
        if (current == null) {
            return Result.ok(null);
        }
        UserVO vo = new UserVO();
        vo.setId(current.id());
        vo.setUsername(current.username());
        vo.setNickname(current.nickname());
        vo.setPhone(current.phone());
        vo.setAvatarUrl(current.avatarUrl());
        return Result.ok(vo);
    }

    private void writeTokenCookie(HttpServletResponse response, String value, int maxAge) {
        Cookie cookie = new Cookie(AuthInterceptor.TOKEN_COOKIE, value);
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        if (maxAge >= 0) {
            cookie.setMaxAge(maxAge);
        }
        response.addCookie(cookie);
    }
}
