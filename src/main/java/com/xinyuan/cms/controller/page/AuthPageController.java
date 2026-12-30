package com.xinyuan.cms.controller.page;

import com.xinyuan.cms.security.AuthInterceptor;
import com.xinyuan.cms.security.AuthCookieService;
import com.xinyuan.cms.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 认证页面控制器：只返回视图名 / 重定向，业务逻辑在 {@link AuthService}。
 */
@Controller
public class AuthPageController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    public AuthPageController(AuthService authService, AuthCookieService authCookieService) {
        this.authService = authService;
        this.authCookieService = authCookieService;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String next, Model model) {
        // 统一只接受站内路径作为回跳地址，非法值（外部地址、协议相对地址）丢弃
        model.addAttribute("next", normalizeNext(next));
        return "auth/login";
    }

    /**
     * 规范化登录后的回跳地址：仅允许以单个 "/" 开头的站内路径，否则返回空串（由登录页回退到工作台首页）。
     */
    static String normalizeNext(String next) {
        if (next == null || next.isBlank()) {
            return "";
        }
        String value = next.trim();
        if (!value.startsWith("/") || value.startsWith("//") || value.indexOf("\\") >= 0) {
            return "";
        }
        return value;
    }

    @GetMapping("/register")
    public String registerPage() {
        return "auth/register";
    }

    /**
     * 退出登录：清除令牌并回到登录页。
     */
    @PostMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(AuthInterceptor.resolveToken(request));
        authCookieService.clearCookie(response);
        return "redirect:/login";
    }
}
