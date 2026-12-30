package com.xinyuan.cms.config;

import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.security.CsrfInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 页面层公共模型：把当前登录用户注入到所有页面模板的 Model（导航栏渲染用）。
 * <p>模板中通过 ${currentUser} 读取，未登录时为空。</p>
 */
@ControllerAdvice(basePackages = "com.xinyuan.cms.controller.page")
public class GlobalModelAdvice {

    /**
     * 静态资源版本号：用于 app.css / app.js 的 URL 追加 ?v=xxx，避免浏览器缓存旧样式。
     * <p>版本号取自应用启动时间，进程重启后自动变化，
     * 前端改动无需手动清缓存即可生效。</p>
     */
    private static final String ASSET_VERSION = String.valueOf(System.currentTimeMillis());

    @ModelAttribute("currentUser")
    public AuthContext.CurrentUser currentUser() {
        return AuthContext.get();
    }

    /**
     * 静态资源版本号，模板中通过 ${assetVersion} 读取。
     */
    @ModelAttribute("assetVersion")
    public String assetVersion() {
        return ASSET_VERSION;
    }

    /**
     * 当前请求的 CSRF 令牌，模板通过 meta 和表单隐藏字段渲染给页面脚本。
     */
    @ModelAttribute("csrfToken")
    public String csrfToken(HttpServletRequest request) {
        Object token = request.getAttribute(CsrfInterceptor.CSRF_TOKEN_ATTRIBUTE);
        return token == null ? null : token.toString();
    }
}
