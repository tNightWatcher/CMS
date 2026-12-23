package com.xinyuan.cms.controller.page;

import com.xinyuan.cms.security.CurrentUser;
import com.xinyuan.cms.service.ProfileService;
import com.xinyuan.cms.vo.UserVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 个人信息页面控制器：仅通过右上角用户入口进入，不加入左侧菜单。
 */
@Controller
public class ProfilePageController {

    private final ProfileService profileService;

    public ProfilePageController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public String profilePage(Model model) {
        UserVO profile = profileService.getProfile(CurrentUser.requireUserId());
        model.addAttribute("profile", profile);
        model.addAttribute("pageTitle", "个人信息");
        return "profile/index";
    }
}
