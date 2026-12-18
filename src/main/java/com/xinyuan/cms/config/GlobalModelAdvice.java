package com.xinyuan.cms.config;

import com.xinyuan.cms.security.AuthContext;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 页面层公共模型：把当前登录用户注入到所有页面模板的 Model（导航栏渲染用）。
 * <p>模板中通过 ${currentUser} 读取，未登录时为空。</p>
 */
@ControllerAdvice(basePackages = "com.xinyuan.cms.controller.page")
public class GlobalModelAdvice {

    @ModelAttribute("currentUser")
    public AuthContext.CurrentUser currentUser() {
        return AuthContext.get();
    }
}
